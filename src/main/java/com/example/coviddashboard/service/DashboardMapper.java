package com.example.coviddashboard.service;

import com.example.coviddashboard.model.DailyPoint;
import com.example.coviddashboard.model.DashboardResponse;
import com.example.coviddashboard.model.MetricSnapshot;
import com.example.coviddashboard.model.StateSummary;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

@Component
public class DashboardMapper {
    private final JsonFactory jsonFactory = new JsonFactory();
    private static final Map<String, String> STATE_NAMES = Map.ofEntries(
            Map.entry("AN", "Andaman and Nicobar Islands"),
            Map.entry("AP", "Andhra Pradesh"),
            Map.entry("AR", "Arunachal Pradesh"),
            Map.entry("AS", "Assam"),
            Map.entry("BR", "Bihar"),
            Map.entry("CH", "Chandigarh"),
            Map.entry("CT", "Chhattisgarh"),
            Map.entry("DN", "Dadra and Nagar Haveli and Daman and Diu"),
            Map.entry("DD", "Daman and Diu"),
            Map.entry("DL", "Delhi"),
            Map.entry("GA", "Goa"),
            Map.entry("GJ", "Gujarat"),
            Map.entry("HR", "Haryana"),
            Map.entry("HP", "Himachal Pradesh"),
            Map.entry("JK", "Jammu and Kashmir"),
            Map.entry("JH", "Jharkhand"),
            Map.entry("KA", "Karnataka"),
            Map.entry("KL", "Kerala"),
            Map.entry("LA", "Ladakh"),
            Map.entry("LD", "Lakshadweep"),
            Map.entry("MP", "Madhya Pradesh"),
            Map.entry("MH", "Maharashtra"),
            Map.entry("MN", "Manipur"),
            Map.entry("ML", "Meghalaya"),
            Map.entry("MZ", "Mizoram"),
            Map.entry("NL", "Nagaland"),
            Map.entry("OR", "Odisha"),
            Map.entry("PB", "Punjab"),
            Map.entry("PY", "Puducherry"),
            Map.entry("RJ", "Rajasthan"),
            Map.entry("SK", "Sikkim"),
            Map.entry("TN", "Tamil Nadu"),
            Map.entry("TG", "Telangana"),
            Map.entry("TR", "Tripura"),
            Map.entry("UP", "Uttar Pradesh"),
            Map.entry("UT", "Uttarakhand"),
            Map.entry("WB", "West Bengal")
    );

    public DashboardResponse toDashboard(JsonNode root) {
        JsonNode national = root.path("TT");
        if (national.isMissingNode() || national.isNull()) {
            throw new DataSourceUnavailableException("The COVID data feed does not contain national totals (TT).");
        }

        JsonNode meta = national.path("meta");
        JsonNode stateData = national.path("total");
        List<StateSummary> states = new ArrayList<>();
        root.fields().forEachRemaining(entry -> {
            String code = entry.getKey();
            JsonNode state = entry.getValue();
            if (!"TT".equals(code) && state.has("total")) {
                states.add(new StateSummary(
                        code,
                        STATE_NAMES.getOrDefault(code, code),
                        snapshot(state.path("total")),
                        nullableLong(state.path("delta").path("confirmed"))
                ));
            }
        });
        states.sort(Comparator.comparing(StateSummary::name));

        LocalDate date = parseDate(textOrNull(meta.path("date")));
        String updatedAt = textOrNull(meta.path("last_updated"));
        return new DashboardResponse(date, updatedAt, snapshot(stateData), List.copyOf(states));
    }

    public List<DailyPoint> toTimeSeries(JsonNode root, String stateCode, String metric, int days) {
        JsonNode dates = root.path(stateCode).path("dates");
        if (!dates.isObject()) {
            throw new DataSourceUnavailableException("The time-series feed does not contain data for " + stateCode + ".");
        }

        TreeMap<LocalDate, Long> sorted = new TreeMap<>();
        dates.fields().forEachRemaining(entry -> {
            LocalDate date = parseDate(entry.getKey());
            if (date != null) {
                Long value = nullableLong(entry.getValue().path("delta").path(metric));
                if (value != null) {
                    sorted.put(date, value);
                }
            }
        });

        return points(sorted, days);
    }

    public List<DailyPoint> toTimeSeries(InputStream input, String stateCode, String metric, int days) throws IOException {
        try (JsonParser parser = jsonFactory.createParser(input)) {
            if (parser.nextToken() != JsonToken.START_OBJECT) {
                throw new DataSourceUnavailableException("The COVID time-series feed returned invalid JSON.");
            }

            while (parser.nextToken() != JsonToken.END_OBJECT) {
                String code = parser.currentName();
                JsonToken valueToken = parser.nextToken();
                if (stateCode.equals(code) && valueToken == JsonToken.START_OBJECT) {
                    return readStateTimeSeries(parser, metric, days);
                }
                if (valueToken != null) {
                    parser.skipChildren();
                }
            }
        }
        throw new DataSourceUnavailableException("The time-series feed does not contain data for " + stateCode + ".");
    }

    private List<DailyPoint> readStateTimeSeries(JsonParser parser, String metric, int days) throws IOException {
        TreeMap<LocalDate, Long> sorted = new TreeMap<>();
        while (parser.nextToken() != JsonToken.END_OBJECT) {
            String field = parser.currentName();
            JsonToken valueToken = parser.nextToken();
            if ("dates".equals(field) && valueToken == JsonToken.START_OBJECT) {
                readDates(parser, metric, sorted);
            } else if (valueToken != null) {
                parser.skipChildren();
            }
        }
        return points(sorted, days);
    }

    private void readDates(JsonParser parser, String metric, TreeMap<LocalDate, Long> sorted) throws IOException {
        while (parser.nextToken() != JsonToken.END_OBJECT) {
            String dateText = parser.currentName();
            JsonToken valueToken = parser.nextToken();
            LocalDate date = parseDate(dateText);
            if (valueToken == JsonToken.START_OBJECT) {
                Long value = readDailyMetric(parser, metric);
                if (date != null && value != null) {
                    sorted.put(date, value);
                }
            } else if (valueToken != null) {
                parser.skipChildren();
            }
        }
    }

    private Long readDailyMetric(JsonParser parser, String metric) throws IOException {
        Long result = null;
        while (parser.nextToken() != JsonToken.END_OBJECT) {
            String field = parser.currentName();
            JsonToken valueToken = parser.nextToken();
            if ("delta".equals(field) && valueToken == JsonToken.START_OBJECT) {
                while (parser.nextToken() != JsonToken.END_OBJECT) {
                    String deltaField = parser.currentName();
                    JsonToken deltaValue = parser.nextToken();
                    if (metric.equals(deltaField) && deltaValue != null && deltaValue.isNumeric()) {
                        result = parser.getValueAsLong();
                    } else if (deltaValue != null) {
                        parser.skipChildren();
                    }
                }
            } else if (valueToken != null) {
                parser.skipChildren();
            }
        }
        return result;
    }

    private List<DailyPoint> points(TreeMap<LocalDate, Long> sorted, int days) {
        return sorted.entrySet().stream()
                .skip(Math.max(0, sorted.size() - days))
                .map(entry -> new DailyPoint(entry.getKey(), entry.getValue()))
                .toList();
    }

    private MetricSnapshot snapshot(JsonNode totals) {
        Long confirmed = nullableLong(totals.path("confirmed"));
        Long recovered = nullableLong(totals.path("recovered"));
        Long deceased = nullableLong(totals.path("deceased"));
        Long active = confirmed == null || recovered == null || deceased == null
                ? null
                : confirmed - recovered - deceased;

        return new MetricSnapshot(
                confirmed,
                active,
                recovered,
                deceased,
                nullableLong(totals.path("tested")),
                nullableLong(totals.path("vaccinated1")),
                nullableLong(totals.path("vaccinated2"))
        );
    }

    private Long nullableLong(JsonNode node) {
        return node.isNumber() ? node.longValue() : null;
    }

    private String textOrNull(JsonNode node) {
        return node.isTextual() ? node.textValue() : null;
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.length() < 10) {
            return null;
        }
        try {
            return LocalDate.parse(value.substring(0, 10));
        } catch (DateTimeParseException exception) {
            return null;
        }
    }
}
