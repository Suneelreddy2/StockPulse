package com.stockpulse.service;

import com.stockpulse.dto.*;
import com.stockpulse.entity.InventorySnapshot;
import com.stockpulse.entity.PriceHistory;
import com.stockpulse.entity.PricingSuggestion;
import com.stockpulse.entity.Product;
import com.stockpulse.entity.ReorderSuggestion;
import com.stockpulse.enums.SuggestionStatus;
import com.stockpulse.enums.TriggerReason;
import com.stockpulse.exception.InvalidStateException;
import com.stockpulse.exception.ResourceNotFoundException;
import com.stockpulse.repository.InventorySnapshotRepository;
import com.stockpulse.repository.PriceHistoryRepository;
import com.stockpulse.repository.PricingSuggestionRepository;
import com.stockpulse.repository.ProductRepository;
import com.stockpulse.repository.ReorderSuggestionRepository;
import com.stockpulse.strategy.RuleBasedPricingStrategy;
import com.stockpulse.strategy.RuleBasedReorderStrategy;
import com.stockpulse.strategy.StrategyRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

@Service
public class RecommendationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);

    private final ProductRepository productRepository;
    private final PricingSuggestionRepository pricingSuggestionRepository;
    private final ReorderSuggestionRepository reorderSuggestionRepository;
    private final InventorySnapshotRepository inventorySnapshotRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final CategoryMetricsService categoryMetricsService;
    private final StrategyRegistry strategyRegistry;
    private final RuleBasedPricingStrategy ruleBasedPricingStrategy;
    private final RuleBasedReorderStrategy ruleBasedReorderStrategy;
    private final Executor stockPulseExecutor;
    private final TransactionTemplate transactionTemplate;
    private final BigDecimal minApprovedMultiplier;
    private final BigDecimal maxApprovedMultiplier;

    private final ConcurrentHashMap<String, Object> deduplicationLocks = new ConcurrentHashMap<>();

    public RecommendationService(
            ProductRepository productRepository,
            PricingSuggestionRepository pricingSuggestionRepository,
            ReorderSuggestionRepository reorderSuggestionRepository,
            InventorySnapshotRepository inventorySnapshotRepository,
            PriceHistoryRepository priceHistoryRepository,
            CategoryMetricsService categoryMetricsService,
            StrategyRegistry strategyRegistry,
            RuleBasedPricingStrategy ruleBasedPricingStrategy,
            RuleBasedReorderStrategy ruleBasedReorderStrategy,
            Executor stockPulseExecutor,
            TransactionTemplate transactionTemplate,
            @Value("${stockpulse.pricing.min-approved-multiplier:0.20}") BigDecimal minApprovedMultiplier,
            @Value("${stockpulse.pricing.max-approved-multiplier:5.00}") BigDecimal maxApprovedMultiplier) {
        this.productRepository = productRepository;
        this.pricingSuggestionRepository = pricingSuggestionRepository;
        this.reorderSuggestionRepository = reorderSuggestionRepository;
        this.inventorySnapshotRepository = inventorySnapshotRepository;
        this.priceHistoryRepository = priceHistoryRepository;
        this.categoryMetricsService = categoryMetricsService;
        this.strategyRegistry = strategyRegistry;
        this.ruleBasedPricingStrategy = ruleBasedPricingStrategy;
        this.ruleBasedReorderStrategy = ruleBasedReorderStrategy;
        this.stockPulseExecutor = stockPulseExecutor;
        this.transactionTemplate = transactionTemplate;
        this.minApprovedMultiplier = minApprovedMultiplier;
        this.maxApprovedMultiplier = maxApprovedMultiplier;
    }

    @Transactional
    public PricingSuggestionResponse generateManualPricingSuggestion(String productId) {
        Product product = findProductOrThrow(productId);
        double peerAvg = categoryMetricsService.getCategoryPeerAverageVelocity(product);
        AdvisorContext context = new AdvisorContext(product, peerAvg, TriggerReason.MANUAL);

        PricingDecision decision = executePricingWithSafetyFallback(context);
        PricingSuggestion saved = persistPricingSuggestion(product, decision, TriggerReason.MANUAL);
        return PricingSuggestionResponse.from(saved);
    }

    @Transactional
    public ReorderSuggestionResponse generateManualReorderSuggestion(String productId) {
        Product product = findProductOrThrow(productId);
        double peerAvg = categoryMetricsService.getCategoryPeerAverageVelocity(product);
        AdvisorContext context = new AdvisorContext(product, peerAvg, TriggerReason.MANUAL);

        ReorderDecision decision = executeReorderWithSafetyFallback(context);
        ReorderSuggestion saved = persistReorderSuggestion(product, decision, TriggerReason.MANUAL);
        return ReorderSuggestionResponse.from(saved);
    }

    /**
     * Bonus SSE endpoint: streams analysis progress and AI reasoning tokens before persisting the suggestion.
     */
    public SseEmitter streamManualPricingSuggestion(String productId) {
        // Validate product existence synchronously so missing SKUs fail immediately with 404
        findProductOrThrow(productId);
        SseEmitter emitter = new SseEmitter(30_000L);
        stockPulseExecutor.execute(() -> {
            try {
                Product product = findProductOrThrow(productId);
                double peerAvg = categoryMetricsService.getCategoryPeerAverageVelocity(product);
                AdvisorContext context = new AdvisorContext(product, peerAvg, TriggerReason.MANUAL);

                emitter.send(SseEmitter.event().name("status").data(
                        "Analyzing " + product.getName() + " (" + strategyRegistry.getActiveMode() + ")..."));

                PricingDecision decision = executePricingWithSafetyFallback(context);

                String reasoning = decision.reasoning() != null ? decision.reasoning() : "";
                String[] words = reasoning.isBlank() ? new String[0] : reasoning.split(" ");
                StringBuilder chunk = new StringBuilder();
                for (int i = 0; i < words.length; i++) {
                    chunk.append(words[i]).append(i < words.length - 1 ? " " : "");
                    if ((i + 1) % 4 == 0 || i == words.length - 1) {
                        emitter.send(SseEmitter.event().name("token").data(chunk.toString()));
                        chunk.setLength(0);
                        Thread.sleep(35);
                    }
                }

                // Re-fetch inside transaction to avoid overwriting concurrent stock/price mutations
                PricingSuggestionResponse response = transactionTemplate.execute(status -> {
                    Product freshProduct = findProductOrThrow(productId);
                    PricingSuggestion saved = persistPricingSuggestion(freshProduct, decision, TriggerReason.MANUAL);
                    return PricingSuggestionResponse.from(saved);
                });
                emitter.send(SseEmitter.event().name("complete").data(response));
                emitter.complete();
            } catch (Exception ex) {
                log.warn("SSE pricing stream failed for product {}: {}", productId, ex.getMessage());
                try {
                    emitter.send(SseEmitter.event().name("error").data(
                            ex.getMessage() != null ? ex.getMessage() : "Streaming failed"));
                } catch (Exception ignored) {
                    // Client may already have disconnected
                }
                emitter.completeWithError(ex);
            }
        });
        return emitter;
    }

    public void generateAsyncRecommendations(String productId, TriggerReason triggerReason, double peerAvgVelocity) {
        Product product = productRepository.findById(productId).orElse(null);
        if (product == null) {
            log.warn("Product {} not found during async recommendation generation", productId);
            return;
        }
        AdvisorContext context = new AdvisorContext(product, peerAvgVelocity, triggerReason);

        Object pricingLock = deduplicationLocks.computeIfAbsent(productId + ":" + triggerReason + ":PRICING", k -> new Object());
        synchronized (pricingLock) {
            if (!pricingSuggestionRepository.existsByProductIdAndTriggerReasonAndStatus(
                    productId, triggerReason, SuggestionStatus.PENDING)) {
                PricingDecision decision = executePricingWithSafetyFallback(context);
                persistPricingSuggestion(product, decision, triggerReason);
                log.info("Generated async PricingSuggestion for {} ({}) -> ${} ({})",
                        productId, triggerReason, decision.recommendedPrice(), decision.direction());
            } else {
                log.debug("Skipped duplicate PENDING PricingSuggestion for {} ({})", productId, triggerReason);
            }
        }

        Object reorderLock = deduplicationLocks.computeIfAbsent(productId + ":" + triggerReason + ":REORDER", k -> new Object());
        synchronized (reorderLock) {
            if (!reorderSuggestionRepository.existsByProductIdAndTriggerReasonAndStatus(
                    productId, triggerReason, SuggestionStatus.PENDING)) {
                ReorderDecision decision = executeReorderWithSafetyFallback(context);
                persistReorderSuggestion(product, decision, triggerReason);
                log.info("Generated async ReorderSuggestion for {} ({}) -> {} units",
                        productId, triggerReason, decision.recommendedQuantity());
            } else {
                log.debug("Skipped duplicate PENDING ReorderSuggestion for {} ({})", productId, triggerReason);
            }
        }
    }

    @Transactional
    public PricingSuggestionResponse decidePricingSuggestion(Long suggestionId, SuggestionStatus decision) {
        return decidePricingSuggestion(suggestionId, decision, null);
    }

    @Transactional
    public PricingSuggestionResponse decidePricingSuggestion(Long suggestionId, SuggestionStatus decision, BigDecimal approvedPrice) {
        if (decision != SuggestionStatus.ACCEPTED && decision != SuggestionStatus.REJECTED) {
            throw new IllegalArgumentException("Decision status must be ACCEPTED or REJECTED");
        }
        if (decision == SuggestionStatus.REJECTED && approvedPrice != null) {
            throw new IllegalArgumentException("approvedPrice cannot be supplied when rejecting a pricing suggestion");
        }

        PricingSuggestion suggestion = pricingSuggestionRepository.findById(suggestionId)
                .orElseThrow(() -> new ResourceNotFoundException("Pricing suggestion not found: " + suggestionId));

        if (suggestion.getStatus() != SuggestionStatus.PENDING) {
            throw new InvalidStateException(
                    "Pricing suggestion " + suggestionId + " is already " + suggestion.getStatus());
        }

        Product product = suggestion.getProduct();

        if (decision == SuggestionStatus.ACCEPTED) {
            BigDecimal finalPrice = resolveAndValidateApprovedPrice(product, suggestion, approvedPrice);
            BigDecimal previousPrice = product.getCurrentPrice();

            // Preserve original AI recommendedPrice; record merchantApprovedPrice separately for audit
            suggestion.setMerchantApprovedPrice(finalPrice);
            product.applyApprovedPrice(finalPrice);

            boolean wasEdited = finalPrice.compareTo(suggestion.getRecommendedPrice()) != 0;
            String note = wasEdited
                    ? String.format("Merchant edited & approved suggestion #%d (AI suggested $%s, approved $%s)",
                            suggestion.getId(), suggestion.getRecommendedPrice(), finalPrice)
                    : String.format("Approved suggestion #%d (%s)",
                            suggestion.getId(), suggestion.getStrategyUsed());

            priceHistoryRepository.save(new PriceHistory(
                    product,
                    previousPrice,
                    finalPrice,
                    suggestion.getTriggerReason(),
                    note
            ));
        }

        suggestion.setStatus(decision);
        pricingSuggestionRepository.save(suggestion);

        boolean hasOtherPending = pricingSuggestionRepository.existsByProductIdAndStatus(
                product.getId(), SuggestionStatus.PENDING);
        product.resolvePriceReview(hasOtherPending);
        productRepository.save(product);

        return PricingSuggestionResponse.from(suggestion);
    }

    private BigDecimal resolveAndValidateApprovedPrice(
            Product product, PricingSuggestion suggestion, BigDecimal approvedPrice) {
        if (approvedPrice == null) {
            return suggestion.getRecommendedPrice();
        }
        if (approvedPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Approved price must be greater than zero");
        }

        BigDecimal normalized = approvedPrice.setScale(2, RoundingMode.HALF_UP);
        if (normalized.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Approved price must be at least $0.01");
        }

        BigDecimal basePrice = product.getCurrentPrice();
        BigDecimal minAllowed = basePrice.multiply(minApprovedMultiplier)
                .setScale(2, RoundingMode.HALF_UP)
                .max(new BigDecimal("0.01"));
        BigDecimal maxAllowed = basePrice.multiply(maxApprovedMultiplier)
                .setScale(2, RoundingMode.HALF_UP);

        if (normalized.compareTo(minAllowed) < 0 || normalized.compareTo(maxAllowed) > 0) {
            throw new IllegalArgumentException(String.format(
                    "Approved price $%s is outside allowed bounds ($%s - $%s based on current price $%s)",
                    normalized, minAllowed, maxAllowed, basePrice));
        }
        return normalized;
    }

    @Transactional
    public ReorderSuggestionResponse decideReorderSuggestion(Long suggestionId, SuggestionStatus decision) {
        if (decision != SuggestionStatus.ACCEPTED && decision != SuggestionStatus.REJECTED) {
            throw new IllegalArgumentException("Decision status must be ACCEPTED or REJECTED");
        }
        ReorderSuggestion suggestion = reorderSuggestionRepository.findById(suggestionId)
                .orElseThrow(() -> new ResourceNotFoundException("Reorder suggestion not found: " + suggestionId));

        if (suggestion.getStatus() != SuggestionStatus.PENDING) {
            throw new InvalidStateException(
                    "Reorder suggestion " + suggestionId + " is already " + suggestion.getStatus());
        }

        suggestion.setStatus(decision);
        Product product = suggestion.getProduct();

        if (decision == SuggestionStatus.ACCEPTED) {
            int newStock = product.getStockLevel() + suggestion.getRecommendedQuantity();
            product.updateStock(newStock);
            boolean hasPendingPricing = pricingSuggestionRepository.existsByProductIdAndStatus(
                    product.getId(), SuggestionStatus.PENDING);
            if (hasPendingPricing && newStock > 0) {
                product.markPriceReviewPending();
            }
            productRepository.save(product);

            inventorySnapshotRepository.save(new InventorySnapshot(
                    product,
                    product.getStockLevel(),
                    product.getDemandVelocity(),
                    suggestion.getTriggerReason()
            ));
        }

        reorderSuggestionRepository.save(suggestion);
        return ReorderSuggestionResponse.from(suggestion);
    }

    @Transactional(readOnly = true)
    public PendingSuggestionsResponse getPendingSuggestions() {
        List<PricingSuggestionResponse> pricing = pricingSuggestionRepository
                .findByStatusWithProduct(SuggestionStatus.PENDING)
                .stream()
                .map(PricingSuggestionResponse::from)
                .toList();

        List<ReorderSuggestionResponse> reorder = reorderSuggestionRepository
                .findByStatusWithProduct(SuggestionStatus.PENDING)
                .stream()
                .map(ReorderSuggestionResponse::from)
                .toList();

        return new PendingSuggestionsResponse(pricing, reorder);
    }

    @Transactional(readOnly = true)
    public PendingSuggestionsResponse getAllSuggestions() {
        List<PricingSuggestionResponse> pricing = pricingSuggestionRepository
                .findAllWithProductOrderByCreatedAtDesc()
                .stream()
                .map(PricingSuggestionResponse::from)
                .toList();

        List<ReorderSuggestionResponse> reorder = reorderSuggestionRepository
                .findAllWithProductOrderByCreatedAtDesc()
                .stream()
                .map(ReorderSuggestionResponse::from)
                .toList();

        return new PendingSuggestionsResponse(pricing, reorder);
    }

    protected PricingSuggestion persistPricingSuggestion(Product product, PricingDecision decision, TriggerReason triggerReason) {
        return transactionTemplate.execute(status -> {
            Product managedProduct = findProductOrThrow(product.getId());
            PricingSuggestion suggestion = new PricingSuggestion(
                    managedProduct,
                    managedProduct.getCurrentPrice(),
                    decision.recommendedPrice(),
                    decision.direction(),
                    decision.confidence(),
                    decision.reasoning(),
                    triggerReason,
                    decision.flaggedForReview(),
                    decision.strategyUsed()
            );
            PricingSuggestion saved = pricingSuggestionRepository.save(suggestion);
            managedProduct.markPriceReviewPending();
            productRepository.save(managedProduct);
            return saved;
        });
    }

    protected ReorderSuggestion persistReorderSuggestion(Product product, ReorderDecision decision, TriggerReason triggerReason) {
        return transactionTemplate.execute(status -> {
            Product managedProduct = findProductOrThrow(product.getId());
            ReorderSuggestion suggestion = new ReorderSuggestion(
                    managedProduct,
                    managedProduct.getStockLevel(),
                    decision.recommendedQuantity(),
                    decision.suggestedLeadTimeDays(),
                    decision.confidence(),
                    decision.reasoning(),
                    triggerReason,
                    decision.strategyUsed()
            );
            return reorderSuggestionRepository.save(suggestion);
        });
    }

    private PricingDecision executePricingWithSafetyFallback(AdvisorContext context) {
        try {
            return strategyRegistry.getActivePricingStrategy().recommendPrice(context);
        } catch (Exception ex) {
            log.error("Active pricing strategy threw unexpected error for {}: {}. Using rule-based fallback.",
                    context.product().getId(), ex.getMessage());
            PricingDecision fallback = ruleBasedPricingStrategy.recommendPrice(context);
            return new PricingDecision(
                    fallback.recommendedPrice(),
                    fallback.direction(),
                    fallback.confidence(),
                    "[Safety Fallback -> Rule-Based] " + fallback.reasoning(),
                    fallback.flaggedForReview(),
                    "FALLBACK_RULE_BASED"
            );
        }
    }

    private ReorderDecision executeReorderWithSafetyFallback(AdvisorContext context) {
        try {
            return strategyRegistry.getActiveReorderStrategy().recommendReorder(context);
        } catch (Exception ex) {
            log.error("Active reorder strategy threw unexpected error for {}: {}. Using rule-based fallback.",
                    context.product().getId(), ex.getMessage());
            ReorderDecision fallback = ruleBasedReorderStrategy.recommendReorder(context);
            return new ReorderDecision(
                    fallback.recommendedQuantity(),
                    fallback.suggestedLeadTimeDays(),
                    fallback.confidence(),
                    "[Safety Fallback -> Rule-Based] " + fallback.reasoning(),
                    "FALLBACK_RULE_BASED"
            );
        }
    }

    private Product findProductOrThrow(String productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
    }
}
