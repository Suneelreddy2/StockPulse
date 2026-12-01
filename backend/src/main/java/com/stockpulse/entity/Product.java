package com.stockpulse.entity;

import com.stockpulse.enums.Category;
import com.stockpulse.enums.ProductStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, unique = true, length = 64)
    private String sku;

    @Column(nullable = false, length = 160)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Category category;

    @Column(name = "current_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal currentPrice;

    @Column(name = "stock_level", nullable = false)
    private Integer stockLevel;

    @Column(name = "reorder_threshold", nullable = false)
    private Integer reorderThreshold;

    @Column(name = "demand_velocity", nullable = false)
    private Integer demandVelocity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ProductStatus status = ProductStatus.ACTIVE;

    // Sprint 2 extension placeholders
    @Column(name = "cost_price", precision = 10, scale = 2)
    private BigDecimal costPrice;

    @Column(name = "supplier_id", length = 64)
    private String supplierId;

    public Product() {
    }

    public Product(String id, String sku, String name, Category category,
                   BigDecimal currentPrice, Integer stockLevel, Integer reorderThreshold,
                   Integer demandVelocity, ProductStatus status,
                   BigDecimal costPrice, String supplierId) {
        this.id = id;
        this.sku = sku;
        this.name = name;
        this.category = category;
        this.currentPrice = currentPrice;
        this.stockLevel = stockLevel;
        this.reorderThreshold = reorderThreshold;
        this.demandVelocity = demandVelocity;
        this.status = status != null ? status : (stockLevel != null && stockLevel == 0 ? ProductStatus.OUT_OF_STOCK : ProductStatus.ACTIVE);
        this.costPrice = costPrice;
        this.supplierId = supplierId;
    }

    public void updateStock(int newStockLevel) {
        if (newStockLevel < 0) {
            throw new IllegalArgumentException("Stock level cannot be negative");
        }
        this.stockLevel = newStockLevel;
        if (newStockLevel == 0) {
            this.status = ProductStatus.OUT_OF_STOCK;
        } else if (this.status == ProductStatus.OUT_OF_STOCK) {
            this.status = ProductStatus.ACTIVE;
        }
    }

    public void applyApprovedPrice(BigDecimal newPrice) {
        if (newPrice == null || newPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Price must be positive");
        }
        this.currentPrice = newPrice;
    }

    public void markPriceReviewPending() {
        if (this.status != ProductStatus.OUT_OF_STOCK) {
            this.status = ProductStatus.PRICE_REVIEW_PENDING;
        }
    }

    public void resolvePriceReview(boolean hasOtherPendingPricing) {
        if (this.stockLevel != null && this.stockLevel == 0) {
            this.status = ProductStatus.OUT_OF_STOCK;
        } else if (hasOtherPendingPricing) {
            this.status = ProductStatus.PRICE_REVIEW_PENDING;
        } else {
            this.status = ProductStatus.ACTIVE;
        }
    }

    public boolean isLowStock() {
        return stockLevel != null && reorderThreshold != null && stockLevel < reorderThreshold;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }

    public BigDecimal getCurrentPrice() { return currentPrice; }
    public void setCurrentPrice(BigDecimal currentPrice) { this.currentPrice = currentPrice; }

    public Integer getStockLevel() { return stockLevel; }
    public void setStockLevel(Integer stockLevel) { this.stockLevel = stockLevel; }

    public Integer getReorderThreshold() { return reorderThreshold; }
    public void setReorderThreshold(Integer reorderThreshold) { this.reorderThreshold = reorderThreshold; }

    public Integer getDemandVelocity() { return demandVelocity; }
    public void setDemandVelocity(Integer demandVelocity) { this.demandVelocity = demandVelocity; }

    public ProductStatus getStatus() { return status; }
    public void setStatus(ProductStatus status) { this.status = status; }

    public BigDecimal getCostPrice() { return costPrice; }
    public void setCostPrice(BigDecimal costPrice) { this.costPrice = costPrice; }

    public String getSupplierId() { return supplierId; }
    public void setSupplierId(String supplierId) { this.supplierId = supplierId; }
}
