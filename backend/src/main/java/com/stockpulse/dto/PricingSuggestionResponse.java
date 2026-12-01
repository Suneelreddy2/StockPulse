package com.stockpulse.dto;

import com.stockpulse.entity.PricingSuggestion;
import com.stockpulse.enums.Category;
import com.stockpulse.enums.PriceDirection;
import com.stockpulse.enums.SuggestionStatus;
import com.stockpulse.enums.TriggerReason;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PricingSuggestionResponse(
        Long id,
        String productId,
        String productSku,
        String productName,
        Category productCategory,
        BigDecimal currentPrice,
        BigDecimal recommendedPrice,
        BigDecimal merchantApprovedPrice,
        PriceDirection direction,
        Double confidence,
        String reasoning,
        SuggestionStatus status,
        TriggerReason triggerReason,
        boolean flaggedForReview,
        String strategyUsed,
        LocalDateTime createdAt
) {
    public static PricingSuggestionResponse from(PricingSuggestion suggestion) {
        return new PricingSuggestionResponse(
                suggestion.getId(),
                suggestion.getProduct().getId(),
                suggestion.getProduct().getSku(),
                suggestion.getProduct().getName(),
                suggestion.getProduct().getCategory(),
                suggestion.getCurrentPrice(),
                suggestion.getRecommendedPrice(),
                suggestion.getMerchantApprovedPrice(),
                suggestion.getDirection(),
                suggestion.getConfidence(),
                suggestion.getReasoning(),
                suggestion.getStatus(),
                suggestion.getTriggerReason(),
                suggestion.isFlaggedForReview(),
                suggestion.getStrategyUsed(),
                suggestion.getCreatedAt()
        );
    }
}
