package com.example.coviddashboard.model;

public record MetricSnapshot(
        Long confirmed,
        Long active,
        Long recovered,
        Long deceased,
        Long tested,
        Long vaccinated1,
        Long vaccinated2
) {
}
