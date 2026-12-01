package com.stockpulse.ai;

import com.stockpulse.dto.AdvisorContext;
import com.stockpulse.entity.Product;
import com.stockpulse.enums.TriggerReason;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class PromptBuilder {

    public String buildPricingPrompt(AdvisorContext context) {
        Product product = context.product();
        TriggerReason reason = context.triggerReason();

        if (reason == TriggerReason.INVENTORY_LOW) {
            return buildInventoryLowPricingPrompt(product, context.categoryAverageVelocity());
        } else if (reason == TriggerReason.DEMAND_SPIKE) {
            return buildDemandSpikePricingPrompt(product, context.categoryAverageVelocity());
        }
        return buildManualPricingPrompt(product, context.categoryAverageVelocity(), reason);
    }

    public String buildReorderPrompt(AdvisorContext context) {
        Product product = context.product();
        TriggerReason reason = context.triggerReason();

        if (reason == TriggerReason.DEMAND_SPIKE) {
            return buildDemandSpikeReorderPrompt(product, context.categoryAverageVelocity());
        }
        return buildInventoryLowReorderPrompt(product, context.categoryAverageVelocity(), reason);
    }

    private String buildInventoryLowPricingPrompt(Product p, double categoryAvg) {
        return """
                You are an expert retail merchandising and dynamic pricing advisor for ShopStream.
                SCENARIO: INVENTORY_LOW ALERT (Scarcity vs Clearance Decision)
                
                Stock has fallen below the reorder threshold. You must carefully analyze the merchandising tradeoff:
                1. RAISE PRICE (scarcity pricing) if demand velocity is healthy or strong relative to category peers, to protect remaining units from stocking out before replenishment arrives and capture higher margin.
                2. MAINTAIN PRICE (HOLD) if velocity is moderate and raising price risks stalling conversion before restock.
                3. CLEARANCE DISCOUNT (DECREASE) ONLY if demand velocity is weak/stagnant compared to category peers, suggesting slow-moving stock that should be cleared rather than held.
                
                Product Context:
                - Product Name: %s
                - Category: %s
                - Current Price: $%s
                %s- Current Stock Level: %d units
                - Reorder Threshold: %d units
                - 24h Demand Velocity: %d units/day
                - Category Average Velocity: %.2f units/day
                - Trigger Reason: INVENTORY_LOW
                
                Return ONLY a valid JSON object matching this exact schema (no markdown, no extra text):
                {
                  "recommendedPrice": <number, positive with max 2 decimals>,
                  "direction": "<INCREASE | DECREASE | HOLD>",
                  "confidence": <number between 0.0 and 1.0>,
                  "reasoning": "<2-3 concise sentences explaining the scarcity vs clearance tradeoff>"
                }
                """.formatted(
                p.getName(),
                p.getCategory(),
                p.getCurrentPrice(),
                formatCostLine(p.getCostPrice()),
                p.getStockLevel(),
                p.getReorderThreshold(),
                p.getDemandVelocity(),
                categoryAvg
        );
    }

    private String buildDemandSpikePricingPrompt(Product p, double categoryAvg) {
        double multiple = categoryAvg > 0 ? p.getDemandVelocity() / categoryAvg : p.getDemandVelocity();
        return """
                You are an expert retail merchandising and dynamic pricing advisor for ShopStream.
                SCENARIO: DEMAND_SPIKE ALERT (Viral / Surging Velocity)
                
                This product is experiencing a sharp demand surge well above category norms (%.1fx category average).
                Analyze price elasticity and stock runway:
                - Calculate how many days of stock remain at the current 24h velocity.
                - Recommend a calibrated price adjustment (typically a disciplined increase) that captures margin during peak willingness-to-pay without destroying conversion velocity or causing customer backlash.
                - If stock is critically low relative to spike velocity, factor urgency into the pricing move.
                
                Product Context:
                - Product Name: %s
                - Category: %s
                - Current Price: $%s
                %s- Current Stock Level: %d units
                - Reorder Threshold: %d units
                - 24h Demand Velocity: %d units/day
                - Category Average Velocity: %.2f units/day
                - Trigger Reason: DEMAND_SPIKE
                
                Return ONLY a valid JSON object matching this exact schema (no markdown, no extra text):
                {
                  "recommendedPrice": <number, positive with max 2 decimals>,
                  "direction": "<INCREASE | DECREASE | HOLD>",
                  "confidence": <number between 0.0 and 1.0>,
                  "reasoning": "<2-3 concise sentences explaining demand elasticity, stock runway, and margin capture>"
                }
                """.formatted(
                multiple,
                p.getName(),
                p.getCategory(),
                p.getCurrentPrice(),
                formatCostLine(p.getCostPrice()),
                p.getStockLevel(),
                p.getReorderThreshold(),
                p.getDemandVelocity(),
                categoryAvg
        );
    }

    private String buildManualPricingPrompt(Product p, double categoryAvg, TriggerReason reason) {
        return """
                You are an expert retail merchandising and dynamic pricing advisor for ShopStream.
                SCENARIO: MERCHANDISER PRICING REVIEW (%s)
                
                Evaluate current stock coverage and demand velocity relative to category peers to recommend whether to INCREASE, DECREASE, or HOLD the retail price.
                
                Product Context:
                - Product Name: %s
                - Category: %s
                - Current Price: $%s
                %s- Current Stock Level: %d units
                - Reorder Threshold: %d units
                - 24h Demand Velocity: %d units/day
                - Category Average Velocity: %.2f units/day
                - Trigger Reason: %s
                
                Return ONLY a valid JSON object matching this exact schema (no markdown, no extra text):
                {
                  "recommendedPrice": <number, positive with max 2 decimals>,
                  "direction": "<INCREASE | DECREASE | HOLD>",
                  "confidence": <number between 0.0 and 1.0>,
                  "reasoning": "<2-3 concise sentences explaining the pricing recommendation>"
                }
                """.formatted(
                reason,
                p.getName(),
                p.getCategory(),
                p.getCurrentPrice(),
                formatCostLine(p.getCostPrice()),
                p.getStockLevel(),
                p.getReorderThreshold(),
                p.getDemandVelocity(),
                categoryAvg,
                reason
        );
    }

    private String buildInventoryLowReorderPrompt(Product p, double categoryAvg, TriggerReason reason) {
        return """
                You are an inventory planning and supply chain advisor for ShopStream.
                SCENARIO: REPLENISHMENT RECOMMENDATION (%s)
                
                Recommend an optimal purchase order quantity and estimated supplier lead time in days.
                Balance stockout prevention against overstock holding costs given current velocity and reorder threshold.
                
                Product Context:
                - Product Name: %s
                - Category: %s
                - Current Price: $%s
                - Current Stock Level: %d units
                - Reorder Threshold: %d units
                - 24h Demand Velocity: %d units/day
                - Category Average Velocity: %.2f units/day
                - Trigger Reason: %s
                
                Return ONLY a valid JSON object matching this exact schema (no markdown, no extra text):
                {
                  "recommendedQuantity": <positive integer>,
                  "suggestedLeadTimeDays": <positive integer between 1 and 30>,
                  "confidence": <number between 0.0 and 1.0>,
                  "reasoning": "<2-3 concise sentences explaining days of cover, safety buffer, and order sizing>"
                }
                """.formatted(
                reason,
                p.getName(),
                p.getCategory(),
                p.getCurrentPrice(),
                p.getStockLevel(),
                p.getReorderThreshold(),
                p.getDemandVelocity(),
                categoryAvg,
                reason
        );
    }

    private String buildDemandSpikeReorderPrompt(Product p, double categoryAvg) {
        return """
                You are an inventory planning and supply chain advisor for ShopStream.
                SCENARIO: DEMAND_SPIKE REPLENISHMENT
                
                Demand has spiked well above category norms. Standard reorder quantities will sell out too quickly.
                Size an expedited replenishment order to cover accelerated velocity while hedging against post-spike normalization.
                
                Product Context:
                - Product Name: %s
                - Category: %s
                - Current Price: $%s
                - Current Stock Level: %d units
                - Reorder Threshold: %d units
                - 24h Demand Velocity: %d units/day
                - Category Average Velocity: %.2f units/day
                - Trigger Reason: DEMAND_SPIKE
                
                Return ONLY a valid JSON object matching this exact schema (no markdown, no extra text):
                {
                  "recommendedQuantity": <positive integer>,
                  "suggestedLeadTimeDays": <positive integer between 1 and 30>,
                  "confidence": <number between 0.0 and 1.0>,
                  "reasoning": "<2-3 concise sentences explaining spike run-rate coverage and lead-time urgency>"
                }
                """.formatted(
                p.getName(),
                p.getCategory(),
                p.getCurrentPrice(),
                p.getStockLevel(),
                p.getReorderThreshold(),
                p.getDemandVelocity(),
                categoryAvg
        );
    }

    private String formatCostLine(BigDecimal costPrice) {
        return costPrice != null ? "- Unit Cost (Margin Reference): $" + costPrice + "\n" : "";
    }
}
