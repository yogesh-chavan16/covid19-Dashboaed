package com.example.coviddashboard.model;

import java.time.LocalDate;

public record WorldSummary(
        LocalDate dataDate,
        Long totalCases,
        Long totalDeaths,
        Long totalTests,
        Long totalVaccinations,
        Long peopleVaccinated,
        Long peopleFullyVaccinated
) {
}
