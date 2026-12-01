package com.stockpulse.dto;

import com.stockpulse.enums.PriceDirection;
import java.math.BigDecimal;

public record PricingDecision(
        BigDecimal recommendedPrice,
        PriceDirection direction,
        double confidence,
        String reasoning,
        boolean flaggedForReview,
        String strategyUsed
) {
}
