package com.stockpulse.strategy;

import com.stockpulse.enums.StrategyMode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class StrategyRegistry {

    private final Map<StrategyMode, PricingStrategy> pricingStrategies = new EnumMap<>(StrategyMode.class);
    private final Map<StrategyMode, ReorderStrategy> reorderStrategies = new EnumMap<>(StrategyMode.class);
    private final AtomicReference<StrategyMode> activeMode;

    public StrategyRegistry(
            List<PricingStrategy> pricingStrategyList,
            List<ReorderStrategy> reorderStrategyList,
            @Value("${stockpulse.strategy.active:AI_POWERED}") StrategyMode initialMode) {
        for (PricingStrategy strategy : pricingStrategyList) {
            pricingStrategies.put(strategy.getMode(), strategy);
        }
        for (ReorderStrategy strategy : reorderStrategyList) {
            reorderStrategies.put(strategy.getMode(), strategy);
        }
        this.activeMode = new AtomicReference<>(initialMode);
    }

    public StrategyMode getActiveMode() {
        return activeMode.get();
    }

    public StrategyMode setActiveMode(StrategyMode mode) {
        if (!pricingStrategies.containsKey(mode) || !reorderStrategies.containsKey(mode)) {
            throw new IllegalArgumentException("Unsupported strategy mode: " + mode);
        }
        activeMode.set(mode);
        return mode;
    }

    public PricingStrategy getActivePricingStrategy() {
        StrategyMode mode = activeMode.get();
        PricingStrategy strategy = pricingStrategies.get(mode);
        if (strategy == null) {
            throw new IllegalStateException("No PricingStrategy registered for mode: " + mode);
        }
        return strategy;
    }

    public ReorderStrategy getActiveReorderStrategy() {
        StrategyMode mode = activeMode.get();
        ReorderStrategy strategy = reorderStrategies.get(mode);
        if (strategy == null) {
            throw new IllegalStateException("No ReorderStrategy registered for mode: " + mode);
        }
        return strategy;
    }
}
