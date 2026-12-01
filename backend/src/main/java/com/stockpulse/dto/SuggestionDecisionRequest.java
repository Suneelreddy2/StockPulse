package com.stockpulse.dto;

import com.stockpulse.enums.SuggestionStatus;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record SuggestionDecisionRequest(
        @NotNull(message = "Decision status (ACCEPTED or REJECTED) is required")
        SuggestionStatus status,
        BigDecimal approvedPrice
) {
    public SuggestionDecisionRequest(SuggestionStatus status) {
        this(status, null);
    }
}
