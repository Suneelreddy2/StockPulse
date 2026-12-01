package com.stockpulse.strategy;

import com.stockpulse.dto.AdvisorContext;
import com.stockpulse.dto.ReorderDecision;
import com.stockpulse.entity.Product;
import com.stockpulse.enums.Category;
import com.stockpulse.enums.StrategyMode;
import org.springframework.stereotype.Component;

@Component
public class RuleBasedReorderStrategy implements ReorderStrategy {

    @Override
    public StrategyMode getMode() {
        return StrategyMode.RULE_BASED;
    }

    @Override
    public ReorderDecision recommendReorder(AdvisorContext context) {
        Product product = context.product();
        int currentStock = product.getStockLevel();
        int threshold = product.getReorderThreshold();
        int targetStock = threshold * 3;
        int recommendedQty = Math.max(1, targetStock - currentStock);

        int leadTimeDays = switch (product.getCategory()) {
            case ELECTRONICS -> 7;
            case APPAREL -> 5;
            case HOME -> 6;
        };
        if (currentStock == 0 || (context.categoryAverageVelocity() > 0 && product.getDemandVelocity() > 2.0 * context.categoryAverageVelocity())) {
            leadTimeDays = Math.max(3, leadTimeDays - 2);
        }

        String reasoning = String.format(
                "Rule-based replenishment: target buffer is 3x reorder threshold (%d units). With %d units currently in stock, ordering %d units restores optimal safety stock (estimated %d-day lead time).",
                targetStock, currentStock, recommendedQty, leadTimeDays);

        return new ReorderDecision(recommendedQty, leadTimeDays, 0.80, reasoning, "RULE_BASED");
    }
}
