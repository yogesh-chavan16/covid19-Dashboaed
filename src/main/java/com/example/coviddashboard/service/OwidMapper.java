package com.example.coviddashboard.service;

import com.example.coviddashboard.model.WorldSummary;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import org.springframework.stereotype.Component;

@Component
public class OwidMapper {
    private final JsonFactory jsonFactory = new JsonFactory();

    public WorldSummary readWorldSummary(InputStream input) throws IOException {
        try (JsonParser parser = jsonFactory.createParser(input)) {
            if (parser.nextToken() != JsonToken.START_OBJECT) {
                throw new DataSourceUnavailableException("The Our World in Data feed returned invalid JSON.");
            }

            while (parser.nextToken() != JsonToken.END_OBJECT) {
                String key = parser.currentName();
                JsonToken valueToken = parser.nextToken();
                if ("OWID_WRL".equals(key)) {
                    return readWorldEntry(parser);
                }
                if (valueToken != null) {
                    parser.skipChildren();
                }
            }
        }
        throw new DataSourceUnavailableException("The Our World in Data feed does not contain the global OWID_WRL series.");
    }

    private WorldSummary readWorldEntry(JsonParser parser) throws IOException {
        if (parser.currentToken() != JsonToken.START_OBJECT) {
            parser.skipChildren();
            throw new DataSourceUnavailableException("The global series in the Our World in Data feed is invalid.");
        }

        WorldSummary latest = null;
        while (parser.nextToken() != JsonToken.END_OBJECT) {
            String field = parser.currentName();
            JsonToken token = parser.nextToken();
            if ("data".equals(field) && token == JsonToken.START_ARRAY) {
                latest = readLatestDataPoint(parser);
            } else if (token != null) {
                parser.skipChildren();
            }
        }
        if (latest == null) {
            throw new DataSourceUnavailableException("The global series in the Our World in Data feed contains no dated records.");
        }
        return latest;
    }

    private WorldSummary readLatestDataPoint(JsonParser parser) throws IOException {
        WorldSummary latest = null;
        while (parser.nextToken() != JsonToken.END_ARRAY) {
            if (parser.currentToken() == JsonToken.START_OBJECT) {
                WorldSummary point = readDataPoint(parser);
                if (point != null && (latest == null || point.dataDate().isAfter(latest.dataDate()))) {
                    latest = point;
                }
            } else if (parser.currentToken() != null) {
                parser.skipChildren();
            }
        }
        return latest;
    }

    private WorldSummary readDataPoint(JsonParser parser) throws IOException {
        LocalDate date = null;
        Long cases = null;
        Long deaths = null;
        Long tests = null;
        Long vaccinations = null;
        Long peopleVaccinated = null;
        Long peopleFullyVaccinated = null;

        while (parser.nextToken() != JsonToken.END_OBJECT) {
            String field = parser.currentName();
            JsonToken token = parser.nextToken();
            if ("date".equals(field) && token == JsonToken.VALUE_STRING) {
                date = parseDate(parser.getText());
            } else if ("total_cases".equals(field)) {
                cases = number(parser);
            } else if ("total_deaths".equals(field)) {
                deaths = number(parser);
            } else if ("total_tests".equals(field)) {
                tests = number(parser);
            } else if ("total_vaccinations".equals(field)) {
                vaccinations = number(parser);
            } else if ("people_vaccinated".equals(field)) {
                peopleVaccinated = number(parser);
            } else if ("people_fully_vaccinated".equals(field)) {
                peopleFullyVaccinated = number(parser);
            } else if (token != null) {
                parser.skipChildren();
            }
        }

        if (date == null) {
            return null;
        }
        return new WorldSummary(date, cases, deaths, tests, vaccinations, peopleVaccinated, peopleFullyVaccinated);
    }

    private Long number(JsonParser parser) throws IOException {
        return parser.currentToken() != null && parser.currentToken().isNumeric()
                ? parser.getValueAsLong()
                : null;
    }

    private LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            return null;
        }
    }
}
