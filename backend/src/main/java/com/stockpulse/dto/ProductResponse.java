package com.stockpulse.dto;

import com.stockpulse.entity.Product;
import com.stockpulse.enums.Category;
import com.stockpulse.enums.ProductStatus;
import java.math.BigDecimal;

public record ProductResponse(
        String id,
        String sku,
        String name,
        Category category,
        BigDecimal currentPrice,
        Integer stockLevel,
        Integer reorderThreshold,
        Integer demandVelocity,
        ProductStatus status,
        BigDecimal costPrice,
        String supplierId,
        boolean lowStock
) {
    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getCategory(),
                product.getCurrentPrice(),
                product.getStockLevel(),
                product.getReorderThreshold(),
                product.getDemandVelocity(),
                product.getStatus(),
                product.getCostPrice(),
                product.getSupplierId(),
                product.isLowStock()
        );
    }
}
