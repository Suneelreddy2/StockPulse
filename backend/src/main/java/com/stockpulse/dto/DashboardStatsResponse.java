package com.stockpulse.dto;

import com.stockpulse.enums.Category;
import com.stockpulse.enums.StrategyMode;
import java.util.Map;

public record DashboardStatsResponse(
        long totalProducts,
        long lowStockProducts,
        long outOfStockProducts,
        long pendingPricingSuggestions,
        long pendingReorderSuggestions,
        long demandSpikeProducts,
        StrategyMode activeStrategy,
        Map<Category, Double> categoryAverageVelocities
) {
}
