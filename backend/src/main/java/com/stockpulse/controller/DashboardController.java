package com.stockpulse.controller;

import com.stockpulse.dto.DashboardStatsResponse;
import com.stockpulse.dto.InventoryAlertsResponse;
import com.stockpulse.service.DashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/dashboard/stats")
    public ResponseEntity<DashboardStatsResponse> getStats() {
        return ResponseEntity.ok(dashboardService.getStats());
    }

    @GetMapping("/inventory/alerts")
    public ResponseEntity<InventoryAlertsResponse> getAlerts() {
        return ResponseEntity.ok(dashboardService.getAlerts());
    }
}
