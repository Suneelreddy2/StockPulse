package com.stockpulse.service;

import com.stockpulse.dto.*;
import com.stockpulse.entity.Product;
import com.stockpulse.enums.ProductStatus;
import com.stockpulse.enums.SuggestionStatus;
import com.stockpulse.repository.InventorySnapshotRepository;
import com.stockpulse.repository.PricingSuggestionRepository;
import com.stockpulse.repository.ProductRepository;
import com.stockpulse.repository.ReorderSuggestionRepository;
import com.stockpulse.strategy.StrategyRegistry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DashboardService {

    private final ProductRepository productRepository;
    private final PricingSuggestionRepository pricingSuggestionRepository;
    private final ReorderSuggestionRepository reorderSuggestionRepository;
    private final InventorySnapshotRepository inventorySnapshotRepository;
    private final CategoryMetricsService categoryMetricsService;
    private final StrategyRegistry strategyRegistry;

    public DashboardService(
            ProductRepository productRepository,
            PricingSuggestionRepository pricingSuggestionRepository,
            ReorderSuggestionRepository reorderSuggestionRepository,
            InventorySnapshotRepository inventorySnapshotRepository,
            CategoryMetricsService categoryMetricsService,
            StrategyRegistry strategyRegistry) {
        this.productRepository = productRepository;
        this.pricingSuggestionRepository = pricingSuggestionRepository;
        this.reorderSuggestionRepository = reorderSuggestionRepository;
        this.inventorySnapshotRepository = inventorySnapshotRepository;
        this.categoryMetricsService = categoryMetricsService;
        this.strategyRegistry = strategyRegistry;
    }

    @Transactional(readOnly = true)
    public DashboardStatsResponse getStats() {
        List<Product> allProducts = productRepository.findAll();
        long lowStockCount = allProducts.stream().filter(Product::isLowStock).count();
        long outOfStockCount = allProducts.stream()
                .filter(p -> p.getStatus() == ProductStatus.OUT_OF_STOCK || p.getStockLevel() == 0)
                .count();
        long demandSpikeCount = allProducts.stream()
                .filter(p -> categoryMetricsService.isDemandSpike(
                        p, categoryMetricsService.getCategoryPeerAverageVelocity(p)))
                .count();

        return new DashboardStatsResponse(
                allProducts.size(),
                lowStockCount,
                outOfStockCount,
                pricingSuggestionRepository.countByStatus(SuggestionStatus.PENDING),
                reorderSuggestionRepository.countByStatus(SuggestionStatus.PENDING),
                demandSpikeCount,
                strategyRegistry.getActiveMode(),
                categoryMetricsService.getCategoryAverageVelocities()
        );
    }

    @Transactional(readOnly = true)
    public InventoryAlertsResponse getAlerts() {
        List<Product> allProducts = productRepository.findAll();

        List<ProductResponse> lowStock = allProducts.stream()
                .filter(Product::isLowStock)
                .map(ProductResponse::from)
                .toList();

        List<ProductResponse> outOfStock = allProducts.stream()
                .filter(p -> p.getStatus() == ProductStatus.OUT_OF_STOCK || p.getStockLevel() == 0)
                .map(ProductResponse::from)
                .toList();

        List<ProductResponse> demandSpikes = allProducts.stream()
                .filter(p -> categoryMetricsService.isDemandSpike(
                        p, categoryMetricsService.getCategoryPeerAverageVelocity(p)))
                .map(ProductResponse::from)
                .toList();

        List<InventorySnapshotResponse> recentSnapshots = inventorySnapshotRepository
                .findTop30ByOrderByTimestampDesc()
                .stream()
                .map(InventorySnapshotResponse::from)
                .toList();

        return new InventoryAlertsResponse(lowStock, outOfStock, demandSpikes, recentSnapshots);
    }
}
