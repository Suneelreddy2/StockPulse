package com.stockpulse.dto;

import jakarta.validation.constraints.Min;

public record SimulateOrderRequest(
        @Min(value = 1, message = "Order quantity must be at least 1")
        Integer quantity
) {
    public int resolvedQuantity() {
        return quantity == null ? 1 : quantity;
    }
}
