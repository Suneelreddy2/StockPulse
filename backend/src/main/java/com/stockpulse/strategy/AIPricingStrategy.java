package com.stockpulse.strategy;

import com.stockpulse.ai.AIResponseParser;
import com.stockpulse.ai.LLMGateway;
import com.stockpulse.ai.PromptBuilder;
import com.stockpulse.dto.AdvisorContext;
import com.stockpulse.dto.PricingDecision;
import com.stockpulse.enums.StrategyMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class AIPricingStrategy implements PricingStrategy {

    private static final Logger log = LoggerFactory.getLogger(AIPricingStrategy.class);

    private final LLMGateway llmGateway;
    private final PromptBuilder promptBuilder;
    private final AIResponseParser responseParser;
    private final RuleBasedPricingStrategy fallbackStrategy;

    public AIPricingStrategy(
            LLMGateway llmGateway,
            PromptBuilder promptBuilder,
            AIResponseParser responseParser,
            RuleBasedPricingStrategy fallbackStrategy) {
        this.llmGateway = llmGateway;
        this.promptBuilder = promptBuilder;
        this.responseParser = responseParser;
        this.fallbackStrategy = fallbackStrategy;
    }

    @Override
    public StrategyMode getMode() {
        return StrategyMode.AI_POWERED;
    }

    @Override
    public PricingDecision recommendPrice(AdvisorContext context) {
        try {
            String prompt = promptBuilder.buildPricingPrompt(context);
            String rawResponse = llmGateway.callLLM(prompt);
            return responseParser.parseAndValidatePricing(rawResponse, context.product().getCurrentPrice());
        } catch (Exception ex) {
            log.warn("AIPricingStrategy failed for product {}: {}. Falling back to RuleBasedPricingStrategy.",
                    context.product().getId(), ex.getMessage());
            PricingDecision fallback = fallbackStrategy.recommendPrice(context);
            return new PricingDecision(
                    fallback.recommendedPrice(),
                    fallback.direction(),
                    fallback.confidence(),
                    "[AI Fallback -> Rule-Based] " + fallback.reasoning(),
                    fallback.flaggedForReview(),
                    "AI_POWERED (Fallback: RULE_BASED)"
            );
        }
    }
}
