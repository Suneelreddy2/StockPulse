package com.stockpulse.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockpulse.dto.PricingDecision;
import com.stockpulse.dto.ReorderDecision;
import com.stockpulse.enums.PriceDirection;
import com.stockpulse.exception.LLMIntegrationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class AIResponseParser {

    private static final BigDecimal MAX_MULTIPLIER_GUARDRAIL = new BigDecimal("5.00");
    private static final BigDecimal MIN_MULTIPLIER_GUARDRAIL = new BigDecimal("0.20");
    private static final int MAX_REORDER_QUANTITY = 100_000;

    private final ObjectMapper objectMapper;
    private final double maxChangePercent;

    public AIResponseParser(
            ObjectMapper objectMapper,
            @Value("${stockpulse.pricing.max-change-percent:35.0}") double maxChangePercent) {
        this.objectMapper = objectMapper;
        this.maxChangePercent = maxChangePercent;
    }

    public PricingDecision parseAndValidatePricing(String rawResponse, BigDecimal currentPrice) {
        if (currentPrice == null || currentPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Current price must be positive");
        }
        String json = stripMarkdownFences(rawResponse);
        try {
            JsonNode root = objectMapper.readTree(json);

            if (!root.has("recommendedPrice") || !root.get("recommendedPrice").isNumber()) {
                throw new LLMIntegrationException("Missing or non-numeric recommendedPrice");
            }
            BigDecimal recommendedPrice = root.get("recommendedPrice").decimalValue()
                    .setScale(2, RoundingMode.HALF_UP);

            if (recommendedPrice.compareTo(BigDecimal.ZERO) <= 0) {
                throw new LLMIntegrationException("Recommended price must be positive: " + recommendedPrice);
            }

            // Hard guardrail: reject absurd hallucinated prices (e.g., > 5x or < 0.2x current price)
            BigDecimal maxAllowed = currentPrice.multiply(MAX_MULTIPLIER_GUARDRAIL);
            BigDecimal minAllowed = currentPrice.multiply(MIN_MULTIPLIER_GUARDRAIL);
            if (recommendedPrice.compareTo(maxAllowed) > 0 || recommendedPrice.compareTo(minAllowed) < 0) {
                throw new LLMIntegrationException(
                        String.format("Recommended price $%s exceeds sane bounds relative to current price $%s",
                                recommendedPrice, currentPrice));
            }

            String directionRaw = root.path("direction").asText("").trim().toUpperCase();
            PriceDirection direction;
            try {
                direction = PriceDirection.valueOf(directionRaw);
            } catch (IllegalArgumentException ex) {
                throw new LLMIntegrationException("Invalid direction value: " + directionRaw);
            }

            if (direction == PriceDirection.HOLD) {
                recommendedPrice = currentPrice;
            }

            double confidence = validateConfidence(root);
            String reasoning = validateReasoning(root);

            double pctChange = recommendedPrice.subtract(currentPrice)
                    .abs()
                    .divide(currentPrice, 4, RoundingMode.HALF_UP)
                    .doubleValue() * 100.0;

            boolean flagged = pctChange > maxChangePercent;
            if (flagged) {
                reasoning = String.format("[FLAGGED FOR REVIEW: %.1f%% price shift] %s", pctChange, reasoning);
            }

            return new PricingDecision(recommendedPrice, direction, confidence, reasoning, flagged, "AI_POWERED");
        } catch (LLMIntegrationException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new LLMIntegrationException("Failed to parse pricing JSON from LLM: " + ex.getMessage(), ex);
        }
    }

    public ReorderDecision parseAndValidateReorder(String rawResponse, int defaultLeadTimeDays) {
        String json = stripMarkdownFences(rawResponse);
        try {
            JsonNode root = objectMapper.readTree(json);

            if (!root.has("recommendedQuantity") || !root.get("recommendedQuantity").canConvertToInt()) {
                throw new LLMIntegrationException("Missing or invalid recommendedQuantity");
            }
            int quantity = root.get("recommendedQuantity").asInt();
            if (quantity <= 0 || quantity > MAX_REORDER_QUANTITY) {
                throw new LLMIntegrationException("Recommended quantity out of sane bounds: " + quantity);
            }

            int leadTimeDays = defaultLeadTimeDays;
            if (root.has("suggestedLeadTimeDays") && root.get("suggestedLeadTimeDays").canConvertToInt()) {
                int parsedLeadTime = root.get("suggestedLeadTimeDays").asInt();
                if (parsedLeadTime >= 1 && parsedLeadTime <= 90) {
                    leadTimeDays = parsedLeadTime;
                }
            }

            double confidence = validateConfidence(root);
            String reasoning = validateReasoning(root);

            return new ReorderDecision(quantity, leadTimeDays, confidence, reasoning, "AI_POWERED");
        } catch (LLMIntegrationException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new LLMIntegrationException("Failed to parse reorder JSON from LLM: " + ex.getMessage(), ex);
        }
    }

    private double validateConfidence(JsonNode root) {
        if (!root.has("confidence") || !root.get("confidence").isNumber()) {
            throw new LLMIntegrationException("Missing or non-numeric confidence");
        }
        double confidence = root.get("confidence").asDouble();
        if (Double.isNaN(confidence) || confidence < 0.0 || confidence > 1.0) {
            throw new LLMIntegrationException("Confidence must be between 0.0 and 1.0: " + confidence);
        }
        return Math.round(confidence * 100.0) / 100.0;
    }

    private String validateReasoning(JsonNode root) {
        String reasoning = root.path("reasoning").asText("").trim();
        if (reasoning.isBlank()) {
            throw new LLMIntegrationException("LLM reasoning cannot be empty");
        }
        return reasoning.length() > 1900 ? reasoning.substring(0, 1900) : reasoning;
    }

    String stripMarkdownFences(String raw) {
        if (raw == null) {
            throw new LLMIntegrationException("Null response from LLM");
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            int lastFence = trimmed.lastIndexOf("```");
            if (lastFence >= 0) {
                trimmed = trimmed.substring(0, lastFence);
            }
        }
        int startBrace = trimmed.indexOf('{');
        int endBrace = trimmed.lastIndexOf('}');
        if (startBrace >= 0 && endBrace > startBrace) {
            return trimmed.substring(startBrace, endBrace + 1).trim();
        }
        return trimmed.trim();
    }
}
