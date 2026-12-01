package com.stockpulse.dto;

import com.stockpulse.enums.SuggestionStatus;
import jakarta.validation.constraints.NotNull;

public record SuggestionDecisionRequest(
        @NotNull(message = "Decision status (ACCEPTED or REJECTED) is required")
        SuggestionStatus status
) {
}
