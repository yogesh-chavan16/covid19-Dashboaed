package com.example.coviddashboard.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.coviddashboard.model.DashboardResponse;
import com.example.coviddashboard.model.DailyPoint;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class DashboardMapperTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final DashboardMapper mapper = new DashboardMapper();

    @Test
    void mapsNationalTotalsStatesAndMissingMetrics() throws Exception {
        JsonNode input = objectMapper.readTree("""
                {
                  "TT":{"meta":{"date":"2021-10-31","last_updated":"2021-11-01T10:00:00+05:30"},
                       "total":{"confirmed":100,"recovered":70,"deceased":5,"vaccinated1":80,"vaccinated2":20}},
                  "MH":{"total":{"confirmed":50,"recovered":30,"deceased":2},"delta":{"confirmed":4}}
                }
                """);

        DashboardResponse result = mapper.toDashboard(input);

        assertThat(result.dataDate()).hasToString("2021-10-31");
        assertThat(result.totals().active()).isEqualTo(25);
        assertThat(result.totals().tested()).isNull();
        assertThat(result.states()).singleElement().satisfies(state -> {
            assertThat(state.name()).isEqualTo("Maharashtra");
            assertThat(state.dailyConfirmed()).isEqualTo(4);
            assertThat(state.totals().active()).isEqualTo(18);
        });
    }

    @Test
    void rejectsSummaryWithoutNationalTotals() throws Exception {
        JsonNode input = objectMapper.readTree("{\"MH\":{\"total\":{\"confirmed\":1}}}");

        assertThatThrownBy(() -> mapper.toDashboard(input))
                .isInstanceOf(DataSourceUnavailableException.class)
                .hasMessageContaining("national totals");
    }

    @Test
    void sortsTimeSeriesDatesAndReturnsLatestRequestedDays() throws Exception {
        JsonNode input = objectMapper.readTree("""
                {"TT":{"dates":{
                  "2021-01-03":{"delta":{"confirmed":3}},
                  "2021-01-01":{"delta":{"confirmed":1}},
                  "2021-01-02":{"delta":{"confirmed":2}},
                  "2021-01-04":{"total":{"confirmed":4}}
                }}}
                """);

        List<DailyPoint> result = mapper.toTimeSeries(input, "TT", "confirmed", 2);

        assertThat(result).extracting(DailyPoint::date).hasToString("[2021-01-02, 2021-01-03]");
        assertThat(result).extracting(DailyPoint::value).containsExactly(2L, 3L);
    }

    @Test
    void streamsOnlyRequestedStateTimeSeries() throws Exception {
        String input = """
                {
                  "MH":{"dates":{"2021-01-01":{"delta":{"confirmed":99}}}},
                  "TT":{"dates":{
                    "2021-01-03":{"delta":{"confirmed":3}},
                    "2021-01-01":{"delta":{"confirmed":1}},
                    "2021-01-02":{"delta":{"confirmed":2}}
                  }}
                }
                """;

        List<DailyPoint> result = mapper.toTimeSeries(
                new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)),
                "TT",
                "confirmed",
                2
        );

        assertThat(result).extracting(DailyPoint::value).containsExactly(2L, 3L);
    }
}
