package com.stockpulse.dto;

public record ReorderDecision(
        int recommendedQuantity,
        int suggestedLeadTimeDays,
        double confidence,
        String reasoning,
        String strategyUsed
) {
}
