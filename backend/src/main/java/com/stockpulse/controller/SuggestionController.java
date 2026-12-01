package com.stockpulse.controller;

import com.stockpulse.dto.*;
import com.stockpulse.service.RecommendationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
public class SuggestionController {

    private final RecommendationService recommendationService;

    public SuggestionController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @PostMapping("/products/{id}/suggest-pricing")
    public ResponseEntity<PricingSuggestionResponse> suggestPricing(@PathVariable String id) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(recommendationService.generateManualPricingSuggestion(id));
    }

    @PostMapping(value = "/products/{id}/suggest-pricing/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamPricingSuggestion(@PathVariable String id) {
        return recommendationService.streamManualPricingSuggestion(id);
    }

    @PatchMapping("/pricing-suggestions/{id}")
    public ResponseEntity<PricingSuggestionResponse> decidePricingSuggestion(
            @PathVariable Long id,
            @Valid @RequestBody SuggestionDecisionRequest request) {
        return ResponseEntity.ok(recommendationService.decidePricingSuggestion(
                id, request.status(), request.approvedPrice()));
    }

    @PostMapping("/products/{id}/suggest-reorder")
    public ResponseEntity<ReorderSuggestionResponse> suggestReorder(@PathVariable String id) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(recommendationService.generateManualReorderSuggestion(id));
    }

    @PatchMapping("/reorder-suggestions/{id}")
    public ResponseEntity<ReorderSuggestionResponse> decideReorderSuggestion(
            @PathVariable Long id,
            @Valid @RequestBody SuggestionDecisionRequest request) {
        return ResponseEntity.ok(recommendationService.decideReorderSuggestion(id, request.status()));
    }

    @GetMapping("/suggestions/pending")
    public ResponseEntity<PendingSuggestionsResponse> getPendingSuggestions() {
        return ResponseEntity.ok(recommendationService.getPendingSuggestions());
    }

    @GetMapping("/suggestions")
    public ResponseEntity<PendingSuggestionsResponse> getAllSuggestions() {
        return ResponseEntity.ok(recommendationService.getAllSuggestions());
    }
}
