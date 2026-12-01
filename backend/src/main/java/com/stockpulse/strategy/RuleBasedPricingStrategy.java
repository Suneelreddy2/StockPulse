package com.stockpulse.strategy;

import com.stockpulse.dto.AdvisorContext;
import com.stockpulse.dto.PricingDecision;
import com.stockpulse.entity.Product;
import com.stockpulse.enums.PriceDirection;
import com.stockpulse.enums.StrategyMode;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class RuleBasedPricingStrategy implements PricingStrategy {

    private static final BigDecimal TEN_PERCENT_MULTIPLIER = new BigDecimal("1.10");
    private static final BigDecimal FIVE_PERCENT_MULTIPLIER = new BigDecimal("1.05");

    @Override
    public StrategyMode getMode() {
        return StrategyMode.RULE_BASED;
    }

    @Override
    public PricingDecision recommendPrice(AdvisorContext context) {
        Product product = context.product();
        BigDecimal currentPrice = product.getCurrentPrice();
        int stock = product.getStockLevel();
        int threshold = product.getReorderThreshold();
        int velocity = product.getDemandVelocity();
        double categoryAvg = context.categoryAverageVelocity();

        if (stock < threshold) {
            BigDecimal recommended = currentPrice.multiply(TEN_PERCENT_MULTIPLIER)
                    .setScale(2, RoundingMode.HALF_UP);
            String reasoning = String.format(
                    "Rule-based protection: stock (%d) is below reorder threshold (%d). Recommending 10%% increase from $%s to $%s to preserve remaining inventory.",
                    stock, threshold, currentPrice, recommended);
            return new PricingDecision(recommended, PriceDirection.INCREASE, 0.85, reasoning, false, "RULE_BASED");
        }

        if (categoryAvg > 0 && velocity > 2.0 * categoryAvg) {
            BigDecimal recommended = currentPrice.multiply(FIVE_PERCENT_MULTIPLIER)
                    .setScale(2, RoundingMode.HALF_UP);
            String reasoning = String.format(
                    "Rule-based demand capture: 24h velocity (%d) exceeds 2x category average (%.2f). Recommending 5%% increase from $%s to $%s.",
                    velocity, categoryAvg, currentPrice, recommended);
            return new PricingDecision(recommended, PriceDirection.INCREASE, 0.78, reasoning, false, "RULE_BASED");
        }

        String reasoning = String.format(
                "Rule-based hold: stock (%d) is at or above threshold (%d) and demand velocity (%d) is within 2x category average (%.2f). Maintain current price $%s.",
                stock, threshold, velocity, categoryAvg, currentPrice);
        return new PricingDecision(currentPrice, PriceDirection.HOLD, 0.75, reasoning, false, "RULE_BASED");
    }
}
