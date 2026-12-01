package com.stockpulse.strategy;

import com.stockpulse.dto.AdvisorContext;
import com.stockpulse.dto.PricingDecision;
import com.stockpulse.enums.StrategyMode;

public interface PricingStrategy {

    StrategyMode getMode();

    PricingDecision recommendPrice(AdvisorContext context);
}
