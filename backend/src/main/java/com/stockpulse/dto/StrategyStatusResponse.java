package com.stockpulse.dto;

import com.stockpulse.enums.StrategyMode;
import java.util.List;

public record StrategyStatusResponse(
        StrategyMode activeStrategy,
        List<StrategyMode> availableStrategies,
        String llmProvider,
        String llmModel,
        boolean llmApiKeyConfigured
) {
}
