package com.example.coviddashboard.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.coviddashboard.model.WorldSummary;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class OwidMapperTest {
    private final OwidMapper mapper = new OwidMapper();

    @Test
    void streamsOnlyLatestWorldRecordAndSkipsOtherCountries() throws Exception {
        String input = """
                {
                  "AFG":{"location":"Afghanistan","data":[{"date":"2021-01-01","total_cases":1}]},
                  "OWID_WRL":{"location":"World","data":[
                    {"date":"2021-01-02","total_cases":100,"total_deaths":4,"total_tests":500,"total_vaccinations":30},
                    {"date":"2021-01-03","total_cases":120,"total_deaths":5,"people_vaccinated":25,"people_fully_vaccinated":10}
                  ]}
                }
                """;

        WorldSummary result = mapper.readWorldSummary(
                new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8))
        );

        assertThat(result.dataDate()).hasToString("2021-01-03");
        assertThat(result.totalCases()).isEqualTo(120L);
        assertThat(result.totalDeaths()).isEqualTo(5L);
        assertThat(result.totalTests()).isNull();
        assertThat(result.peopleFullyVaccinated()).isEqualTo(10L);
    }
}
