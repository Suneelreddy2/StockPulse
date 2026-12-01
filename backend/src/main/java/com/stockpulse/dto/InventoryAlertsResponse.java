package com.stockpulse.dto;

import java.util.List;

public record InventoryAlertsResponse(
        List<ProductResponse> lowStockProducts,
        List<ProductResponse> outOfStockProducts,
        List<ProductResponse> demandSpikeProducts,
        List<InventorySnapshotResponse> recentSnapshots
) {
}
