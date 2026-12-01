package com.stockpulse.strategy;

import com.stockpulse.ai.AIResponseParser;
import com.stockpulse.ai.LLMGateway;
import com.stockpulse.ai.PromptBuilder;
import com.stockpulse.dto.AdvisorContext;
import com.stockpulse.dto.ReorderDecision;
import com.stockpulse.enums.StrategyMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class AIReorderStrategy implements ReorderStrategy {

    private static final Logger log = LoggerFactory.getLogger(AIReorderStrategy.class);

    private final LLMGateway llmGateway;
    private final PromptBuilder promptBuilder;
    private final AIResponseParser responseParser;
    private final RuleBasedReorderStrategy fallbackStrategy;

    public AIReorderStrategy(
            LLMGateway llmGateway,
            PromptBuilder promptBuilder,
            AIResponseParser responseParser,
            RuleBasedReorderStrategy fallbackStrategy) {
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
    public ReorderDecision recommendReorder(AdvisorContext context) {
        int defaultLeadTime = switch (context.product().getCategory()) {
            case ELECTRONICS -> 7;
            case APPAREL -> 5;
            case HOME -> 6;
        };
        try {
            String prompt = promptBuilder.buildReorderPrompt(context);
            String rawResponse = llmGateway.callLLM(prompt);
            return responseParser.parseAndValidateReorder(rawResponse, defaultLeadTime);
        } catch (Exception ex) {
            log.warn("AIReorderStrategy failed for product {}: {}. Falling back to RuleBasedReorderStrategy.",
                    context.product().getId(), ex.getMessage());
            ReorderDecision fallback = fallbackStrategy.recommendReorder(context);
            return new ReorderDecision(
                    fallback.recommendedQuantity(),
                    fallback.suggestedLeadTimeDays(),
                    fallback.confidence(),
                    "[AI Fallback -> Rule-Based] " + fallback.reasoning(),
                    "AI_POWERED (Fallback: RULE_BASED)"
            );
        }
    }
}
