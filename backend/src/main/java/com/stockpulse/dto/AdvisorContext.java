package com.stockpulse.dto;

import com.stockpulse.entity.Product;
import com.stockpulse.enums.TriggerReason;

public record AdvisorContext(
        Product product,
        double categoryAverageVelocity,
        TriggerReason triggerReason
) {
}
