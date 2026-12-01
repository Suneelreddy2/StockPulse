package com.stockpulse.dto;

import com.stockpulse.enums.Category;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record CreateProductRequest(
        String id,
        @NotBlank(message = "SKU is required") String sku,
        @NotBlank(message = "Name is required") String name,
        @NotNull(message = "Category is required") Category category,
        @NotNull(message = "Current price is required") @DecimalMin(value = "0.01", message = "Price must be positive") BigDecimal currentPrice,
        @NotNull(message = "Stock level is required") @Min(value = 0, message = "Stock level cannot be negative") Integer stockLevel,
        @NotNull(message = "Reorder threshold is required") @Min(value = 1, message = "Reorder threshold must be at least 1") Integer reorderThreshold,
        @Min(value = 0, message = "Demand velocity cannot be negative") Integer demandVelocity,
        @DecimalMin(value = "0.00", message = "Cost price cannot be negative") BigDecimal costPrice,
        String supplierId
) {
}
