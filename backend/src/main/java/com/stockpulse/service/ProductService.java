package com.stockpulse.service;

import com.stockpulse.dto.*;
import com.stockpulse.entity.InventorySnapshot;
import com.stockpulse.entity.PriceHistory;
import com.stockpulse.entity.Product;
import com.stockpulse.enums.Category;
import com.stockpulse.enums.ProductStatus;
import com.stockpulse.enums.SuggestionStatus;
import com.stockpulse.enums.TriggerReason;
import com.stockpulse.event.InventorySignalEvent;
import com.stockpulse.exception.DuplicateResourceException;
import com.stockpulse.exception.InvalidStateException;
import com.stockpulse.exception.ResourceNotFoundException;
import com.stockpulse.repository.InventorySnapshotRepository;
import com.stockpulse.repository.PriceHistoryRepository;
import com.stockpulse.repository.PricingSuggestionRepository;
import com.stockpulse.repository.ProductRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final InventorySnapshotRepository inventorySnapshotRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final PricingSuggestionRepository pricingSuggestionRepository;
    private final CategoryMetricsService categoryMetricsService;
    private final ApplicationEventPublisher eventPublisher;

    public ProductService(
            ProductRepository productRepository,
            InventorySnapshotRepository inventorySnapshotRepository,
            PriceHistoryRepository priceHistoryRepository,
            PricingSuggestionRepository pricingSuggestionRepository,
            CategoryMetricsService categoryMetricsService,
            ApplicationEventPublisher eventPublisher) {
        this.productRepository = productRepository;
        this.inventorySnapshotRepository = inventorySnapshotRepository;
        this.priceHistoryRepository = priceHistoryRepository;
        this.pricingSuggestionRepository = pricingSuggestionRepository;
        this.categoryMetricsService = categoryMetricsService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public ProductResponse createProduct(CreateProductRequest request) {
        if (productRepository.findBySku(request.sku().trim()).isPresent()) {
            throw new DuplicateResourceException("Product with SKU already exists: " + request.sku());
        }

        String id = (request.id() != null && !request.id().isBlank())
                ? request.id().trim()
                : generateNextProductId();

        if (productRepository.existsById(id)) {
            throw new DuplicateResourceException("Product with ID already exists: " + id);
        }

        ProductStatus initialStatus = request.stockLevel() == 0
                ? ProductStatus.OUT_OF_STOCK
                : ProductStatus.ACTIVE;

        Product product = new Product(
                id,
                request.sku().trim(),
                request.name().trim(),
                request.category(),
                request.currentPrice(),
                request.stockLevel(),
                request.reorderThreshold(),
                request.demandVelocity() != null ? request.demandVelocity() : 0,
                initialStatus,
                request.costPrice(),
                request.supplierId()
        );

        Product saved = productRepository.save(product);
        inventorySnapshotRepository.save(new InventorySnapshot(
                saved,
                saved.getStockLevel(),
                saved.getDemandVelocity(),
                TriggerReason.INITIAL
        ));
        priceHistoryRepository.save(new PriceHistory(
                saved,
                null,
                saved.getCurrentPrice(),
                TriggerReason.INITIAL,
                "Initial catalog price"
        ));

        evaluateAndPublishTriggers(saved);
        return ProductResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> listProducts(ProductStatus status, Category category) {
        List<Product> products;
        if (status != null && category != null) {
            products = productRepository.findByStatusAndCategory(status, category);
        } else if (status != null) {
            products = productRepository.findByStatus(status);
        } else if (category != null) {
            products = productRepository.findByCategory(category);
        } else {
            products = productRepository.findAll();
        }
        return products.stream().map(ProductResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse getProduct(String id) {
        return ProductResponse.from(findProductOrThrow(id));
    }

    @Transactional(readOnly = true)
    public List<PriceHistoryResponse> getPriceHistory(String id) {
        findProductOrThrow(id);
        return priceHistoryRepository.findByProductIdOrderByRecordedAtAsc(id)
                .stream()
                .map(PriceHistoryResponse::from)
                .toList();
    }

    @Transactional
    public ProductResponse updateStock(String id, UpdateStockRequest request) {
        Product product = findProductOrThrow(id);
        product.updateStock(request.stockLevel());
        if (product.getStockLevel() > 0
                && pricingSuggestionRepository.existsByProductIdAndStatus(id, SuggestionStatus.PENDING)) {
            product.markPriceReviewPending();
        }
        if (request.demandVelocity() != null) {
            product.setDemandVelocity(request.demandVelocity());
        }
        Product saved = productRepository.save(product);

        double peerAvg = categoryMetricsService.getCategoryPeerAverageVelocity(saved);
        TriggerReason snapshotReason = resolveSnapshotReason(saved, peerAvg, request.triggerReason());
        inventorySnapshotRepository.save(new InventorySnapshot(
                saved,
                saved.getStockLevel(),
                saved.getDemandVelocity(),
                snapshotReason
        ));

        evaluateAndPublishTriggers(saved, peerAvg);
        return ProductResponse.from(saved);
    }

    @Transactional
    public ProductResponse simulateOrder(String id, SimulateOrderRequest request) {
        int quantity = request != null ? request.resolvedQuantity() : 1;
        Product product = findProductOrThrow(id);

        if (product.getStockLevel() <= 0 || product.getStatus() == ProductStatus.OUT_OF_STOCK) {
            throw new InvalidStateException("Cannot place order: product " + id + " is out of stock");
        }
        if (product.getStockLevel() < quantity) {
            throw new InvalidStateException(
                    String.format("Insufficient stock for %s: requested %d, available %d",
                            id, quantity, product.getStockLevel()));
        }

        product.updateStock(product.getStockLevel() - quantity);
        product.setDemandVelocity(product.getDemandVelocity() + quantity);
        Product saved = productRepository.save(product);

        double peerAvg = categoryMetricsService.getCategoryPeerAverageVelocity(saved);
        TriggerReason snapshotReason = resolveSnapshotReason(saved, peerAvg, TriggerReason.MANUAL);
        inventorySnapshotRepository.save(new InventorySnapshot(
                saved,
                saved.getStockLevel(),
                saved.getDemandVelocity(),
                snapshotReason
        ));

        // Publish signals; processed asynchronously after transaction commit
        evaluateAndPublishTriggers(saved, peerAvg);
        return ProductResponse.from(saved);
    }

    private void evaluateAndPublishTriggers(Product product) {
        double peerAvg = categoryMetricsService.getCategoryPeerAverageVelocity(product);
        evaluateAndPublishTriggers(product, peerAvg);
    }

    private void evaluateAndPublishTriggers(Product product, double peerAvg) {
        if (product.isLowStock()) {
            eventPublisher.publishEvent(new InventorySignalEvent(
                    product.getId(),
                    TriggerReason.INVENTORY_LOW,
                    peerAvg
            ));
        }
        if (categoryMetricsService.isDemandSpike(product, peerAvg)) {
            eventPublisher.publishEvent(new InventorySignalEvent(
                    product.getId(),
                    TriggerReason.DEMAND_SPIKE,
                    peerAvg
            ));
        }
    }

    private TriggerReason resolveSnapshotReason(Product product, double peerAvg, TriggerReason explicitReason) {
        if (categoryMetricsService.isDemandSpike(product, peerAvg)) {
            return TriggerReason.DEMAND_SPIKE;
        }
        if (product.isLowStock()) {
            return TriggerReason.INVENTORY_LOW;
        }
        return explicitReason != null ? explicitReason : TriggerReason.MANUAL;
    }

    private Product findProductOrThrow(String id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));
    }

    private String generateNextProductId() {
        long count = productRepository.count() + 1;
        String candidate = String.format("PRD-%03d", count);
        while (productRepository.existsById(candidate)) {
            candidate = "PRD-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        }
        return candidate;
    }
}
