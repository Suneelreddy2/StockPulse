package com.stockpulse.dto;

import com.stockpulse.enums.StrategyMode;
import jakarta.validation.constraints.NotNull;

public record StrategySwitchRequest(
        @NotNull(message = "Strategy mode is required (RULE_BASED or AI_POWERED)")
        StrategyMode strategy
) {
}
