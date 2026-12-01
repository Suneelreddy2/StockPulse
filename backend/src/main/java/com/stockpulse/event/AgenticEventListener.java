package com.stockpulse.event;

import com.stockpulse.service.RecommendationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class AgenticEventListener {

    private static final Logger log = LoggerFactory.getLogger(AgenticEventListener.class);

    private final RecommendationService recommendationService;

    public AgenticEventListener(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @Async("stockPulseExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onInventorySignal(InventorySignalEvent event) {
        log.info("Processing async inventory signal: productId={}, trigger={}, peerAvgVelocity={}",
                event.productId(), event.triggerReason(), event.categoryPeerAverageVelocity());
        try {
            recommendationService.generateAsyncRecommendations(
                    event.productId(),
                    event.triggerReason(),
                    event.categoryPeerAverageVelocity()
            );
        } catch (Exception ex) {
            log.error("Unexpected error in async recommendation loop for product {} ({}): {}",
                    event.productId(), event.triggerReason(), ex.getMessage(), ex);
        }
    }
}
