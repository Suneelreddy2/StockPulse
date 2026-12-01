package com.stockpulse.dto;

import com.stockpulse.enums.TriggerReason;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record UpdateStockRequest(
        @NotNull(message = "Stock level is required")
        @Min(value = 0, message = "Stock level cannot be negative")
        Integer stockLevel,
        @Min(value = 0, message = "Demand velocity cannot be negative")
        Integer demandVelocity,
        TriggerReason triggerReason
) {
}
