package com.stockpulse.dto;

import java.util.List;

public record PendingSuggestionsResponse(
        List<PricingSuggestionResponse> pricingSuggestions,
        List<ReorderSuggestionResponse> reorderSuggestions
) {
}
