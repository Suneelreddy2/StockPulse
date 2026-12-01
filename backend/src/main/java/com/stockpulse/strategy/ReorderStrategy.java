package com.stockpulse.strategy;

import com.stockpulse.dto.AdvisorContext;
import com.stockpulse.dto.ReorderDecision;
import com.stockpulse.enums.StrategyMode;

public interface ReorderStrategy {

    StrategyMode getMode();

    ReorderDecision recommendReorder(AdvisorContext context);
}
