package com.stockpulse.dto;

import com.stockpulse.entity.PriceHistory;
import com.stockpulse.enums.TriggerReason;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PriceHistoryResponse(
        Long id,
        String productId,
        BigDecimal previousPrice,
        BigDecimal price,
        TriggerReason triggerReason,
        String note,
        LocalDateTime recordedAt
) {
    public static PriceHistoryResponse from(PriceHistory entry) {
        return new PriceHistoryResponse(
                entry.getId(),
                entry.getProduct().getId(),
                entry.getPreviousPrice(),
                entry.getPrice(),
                entry.getTriggerReason(),
                entry.getNote(),
                entry.getRecordedAt()
        );
    }
}
