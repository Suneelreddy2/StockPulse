package com.stockpulse.event;

import com.stockpulse.enums.TriggerReason;

public record InventorySignalEvent(
        String productId,
        TriggerReason triggerReason,
        double categoryPeerAverageVelocity
) {
}
