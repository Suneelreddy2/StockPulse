package com.stockpulse.dto;

import com.stockpulse.entity.InventorySnapshot;
import com.stockpulse.enums.TriggerReason;
import java.time.LocalDateTime;

public record InventorySnapshotResponse(
        Long id,
        String productId,
        String productName,
        Integer stockLevel,
        Integer demandVelocity,
        LocalDateTime timestamp,
        TriggerReason triggerReason
) {
    public static InventorySnapshotResponse from(InventorySnapshot snapshot) {
        return new InventorySnapshotResponse(
                snapshot.getId(),
                snapshot.getProduct().getId(),
                snapshot.getProduct().getName(),
                snapshot.getStockLevel(),
                snapshot.getDemandVelocity(),
                snapshot.getTimestamp(),
                snapshot.getTriggerReason()
        );
    }
}
