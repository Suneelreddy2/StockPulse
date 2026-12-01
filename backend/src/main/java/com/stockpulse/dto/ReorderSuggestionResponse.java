package com.stockpulse.dto;

import com.stockpulse.entity.ReorderSuggestion;
import com.stockpulse.enums.Category;
import com.stockpulse.enums.SuggestionStatus;
import com.stockpulse.enums.TriggerReason;
import java.time.LocalDateTime;

public record ReorderSuggestionResponse(
        Long id,
        String productId,
        String productSku,
        String productName,
        Category productCategory,
        Integer currentStock,
        Integer recommendedQuantity,
        Integer suggestedLeadTimeDays,
        Double confidence,
        String reasoning,
        SuggestionStatus status,
        TriggerReason triggerReason,
        String strategyUsed,
        LocalDateTime createdAt
) {
    public static ReorderSuggestionResponse from(ReorderSuggestion suggestion) {
        return new ReorderSuggestionResponse(
                suggestion.getId(),
                suggestion.getProduct().getId(),
                suggestion.getProduct().getSku(),
                suggestion.getProduct().getName(),
                suggestion.getProduct().getCategory(),
                suggestion.getCurrentStock(),
                suggestion.getRecommendedQuantity(),
                suggestion.getSuggestedLeadTimeDays(),
                suggestion.getConfidence(),
                suggestion.getReasoning(),
                suggestion.getStatus(),
                suggestion.getTriggerReason(),
                suggestion.getStrategyUsed(),
                suggestion.getCreatedAt()
        );
    }
}
