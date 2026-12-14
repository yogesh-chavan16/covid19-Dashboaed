package com.example.coviddashboard.web;

import com.example.coviddashboard.model.DailyPoint;
import com.example.coviddashboard.model.DashboardResponse;
import com.example.coviddashboard.model.WorldSummary;
import com.example.coviddashboard.service.DashboardService;
import com.example.coviddashboard.service.OwidDataService;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class DashboardController {
    private final DashboardService dashboardService;
    private final OwidDataService owidDataService;

    public DashboardController(DashboardService dashboardService, OwidDataService owidDataService) {
        this.dashboardService = dashboardService;
        this.owidDataService = owidDataService;
    }

    @GetMapping("/api/dashboard")
    public DashboardResponse dashboard() {
        return dashboardService.getDashboard();
    }

    @GetMapping("/api/world")
    public WorldSummary world() {
        return owidDataService.getWorldSummary();
    }

    @GetMapping("/api/timeseries")
    public List<DailyPoint> timeSeries(
            @RequestParam(defaultValue = "TT") String state,
            @RequestParam(defaultValue = "confirmed") String metric,
            @RequestParam(defaultValue = "30") int days
    ) {
        if (days < 7 || days > 365) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "days must be between 7 and 365.");
        }
        try {
            return dashboardService.getTimeSeries(state.toUpperCase(Locale.ROOT), metric, days);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, exception.getMessage(), exception);
        }
    }
}
