package com.stockpulse.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockpulse.dto.PricingDecision;
import com.stockpulse.dto.ReorderDecision;
import com.stockpulse.enums.PriceDirection;
import com.stockpulse.exception.LLMIntegrationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class AIResponseParserTest {

    private AIResponseParser parser;

    @BeforeEach
    void setUp() {
        parser = new AIResponseParser(new ObjectMapper(), 35.0);
    }

    @Test
    void parsesValidPricingJsonWithMarkdownFences() {
        String raw = """
                ```json
                {
                  "recommendedPrice": 27.99,
                  "direction": "INCREASE",
                  "confidence": 0.85,
                  "reasoning": "Low stock with high velocity supports scarcity pricing."
                }
                ```
                """;
        PricingDecision decision = parser.parseAndValidatePricing(raw, new BigDecimal("24.99"));
        assertEquals(new BigDecimal("27.99"), decision.recommendedPrice());
        assertEquals(PriceDirection.INCREASE, decision.direction());
        assertEquals(0.85, decision.confidence());
        assertFalse(decision.flaggedForReview());
    }

    @Test
    void flagsLargePriceChangeOverThreshold() {
        String raw = """
                {
                  "recommendedPrice": 40.00,
                  "direction": "INCREASE",
                  "confidence": 0.72,
                  "reasoning": "Severe stockout risk."
                }
                """;
        PricingDecision decision = parser.parseAndValidatePricing(raw, new BigDecimal("20.00"));
        assertTrue(decision.flaggedForReview());
        assertTrue(decision.reasoning().startsWith("[FLAGGED FOR REVIEW:"));
    }

    @Test
    void rejectsNegativeOrAbsurdPrice() {
        String negativeJson = """
                {"recommendedPrice": -5.00, "direction": "DECREASE", "confidence": 0.8, "reasoning": "Bad"}
                """;
        assertThrows(LLMIntegrationException.class,
                () -> parser.parseAndValidatePricing(negativeJson, new BigDecimal("25.00")));

        String absurdJson = """
                {"recommendedPrice": 9999.00, "direction": "INCREASE", "confidence": 0.8, "reasoning": "Hallucinated"}
                """;
        assertThrows(LLMIntegrationException.class,
                () -> parser.parseAndValidatePricing(absurdJson, new BigDecimal("25.00")));
    }

    @Test
    void rejectsInvalidConfidenceAndMalformedJson() {
        String badConf = """
                {"recommendedPrice": 26.00, "direction": "INCREASE", "confidence": 1.5, "reasoning": "Out of range"}
                """;
        assertThrows(LLMIntegrationException.class,
                () -> parser.parseAndValidatePricing(badConf, new BigDecimal("25.00")));

        assertThrows(LLMIntegrationException.class,
                () -> parser.parseAndValidatePricing("not valid json at all", new BigDecimal("25.00")));
    }

    @Test
    void validatesReorderJson() {
        String valid = """
                {"recommendedQuantity": 45, "suggestedLeadTimeDays": 4, "confidence": 0.81, "reasoning": "Covers 5-day surge."}
                """;
        ReorderDecision decision = parser.parseAndValidateReorder(valid, 5);
        assertEquals(45, decision.recommendedQuantity());
        assertEquals(4, decision.suggestedLeadTimeDays());
        assertEquals(0.81, decision.confidence());

        String zeroQty = """
                {"recommendedQuantity": 0, "confidence": 0.8, "reasoning": "Invalid zero"}
                """;
        assertThrows(LLMIntegrationException.class, () -> parser.parseAndValidateReorder(zeroQty, 5));
    }
}
