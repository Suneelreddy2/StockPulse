package com.stockpulse.service;

import com.stockpulse.entity.Product;
import com.stockpulse.enums.Category;
import com.stockpulse.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
public class CategoryMetricsService {

    private final ProductRepository productRepository;
    private final double demandSpikeMultiplier;

    public CategoryMetricsService(
            ProductRepository productRepository,
            @Value("${stockpulse.demand-spike.multiplier:3.0}") double demandSpikeMultiplier) {
        this.productRepository = productRepository;
        this.demandSpikeMultiplier = demandSpikeMultiplier;
    }

    /**
     * Computes average 24h demand velocity among category peers (excluding the target product
     * when peers exist) so a single viral SKU does not inflate its own benchmark.
     */
    public double getCategoryPeerAverageVelocity(Product targetProduct) {
        List<Product> categoryProducts = productRepository.findByCategory(targetProduct.getCategory());
        List<Product> peers = categoryProducts.stream()
                .filter(p -> !p.getId().equals(targetProduct.getId()))
                .toList();

        if (!peers.isEmpty()) {
            double peerAvg = peers.stream()
                    .mapToInt(Product::getDemandVelocity)
                    .average()
                    .orElse(0.0);
            if (peerAvg > 0) {
                return Math.round(peerAvg * 100.0) / 100.0;
            }
        }

        double overallAvg = categoryProducts.stream()
                .mapToInt(Product::getDemandVelocity)
                .average()
                .orElse(1.0);
        return Math.max(1.0, Math.round(overallAvg * 100.0) / 100.0);
    }

    public boolean isDemandSpike(Product product, double peerAverageVelocity) {
        return peerAverageVelocity > 0
                && product.getDemandVelocity() > demandSpikeMultiplier * peerAverageVelocity;
    }

    public Map<Category, Double> getCategoryAverageVelocities() {
        Map<Category, Double> map = new EnumMap<>(Category.class);
        for (Category category : Category.values()) {
            Double avg = productRepository.findAverageDemandVelocityByCategory(category);
            map.put(category, avg != null ? Math.round(avg * 100.0) / 100.0 : 0.0);
        }
        return map;
    }
}
