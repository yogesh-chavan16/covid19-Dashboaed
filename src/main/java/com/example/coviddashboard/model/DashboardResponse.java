package com.example.coviddashboard.model;

import java.time.LocalDate;
import java.util.List;

public record DashboardResponse(
        LocalDate dataDate,
        String sourceUpdatedAt,
        MetricSnapshot totals,
        List<StateSummary> states
) {
}
