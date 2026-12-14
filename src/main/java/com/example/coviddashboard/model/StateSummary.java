package com.example.coviddashboard.model;

public record StateSummary(
        String code,
        String name,
        MetricSnapshot totals,
        Long dailyConfirmed
) {
}
