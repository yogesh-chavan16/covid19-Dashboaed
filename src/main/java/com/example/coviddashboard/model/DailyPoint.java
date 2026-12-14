package com.example.coviddashboard.model;

import java.time.LocalDate;

public record DailyPoint(LocalDate date, Long value) {
}
