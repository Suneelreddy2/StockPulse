package com.stockpulse;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockpulse.ai.LLMGateway;
import com.stockpulse.entity.PricingSuggestion;
import com.stockpulse.entity.Product;
import com.stockpulse.entity.ReorderSuggestion;
import com.stockpulse.enums.*;
import com.stockpulse.exception.LLMIntegrationException;
import com.stockpulse.repository.PricingSuggestionRepository;
import com.stockpulse.repository.ProductRepository;
import com.stockpulse.repository.ReorderSuggestionRepository;
import com.stockpulse.service.RecommendationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class StockPulseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private PricingSuggestionRepository pricingSuggestionRepository;

    @Autowired
    private ReorderSuggestionRepository reorderSuggestionRepository;

    @Autowired
    private RecommendationService recommendationService;

    @MockBean
    private LLMGateway llmGateway;

    @BeforeEach
    void setUp() {
        // Default mock returns valid AI JSON depending on pricing vs reorder prompt
        when(llmGateway.getProvider()).thenReturn("gemini");
        when(llmGateway.getModel()).thenReturn("gemini-1.5-flash");
        when(llmGateway.isApiKeyConfigured()).thenReturn(true);
        when(llmGateway.callLLM(anyString())).thenAnswer(invocation -> {
            String prompt = invocation.getArgument(0, String.class);
            if (prompt.contains("recommendedQuantity")) {
                return """
                        {
                          "recommendedQuantity": 60,
                          "suggestedLeadTimeDays": 4,
                          "confidence": 0.86,
                          "reasoning": "AI replenishment covers accelerated velocity and restores safety buffer."
                        }
                        """;
            }
            return """
                    {
                      "recommendedPrice": 59.99,
                      "direction": "INCREASE",
                      "confidence": 0.83,
                      "reasoning": "AI scarcity & demand analysis supports a controlled price increase."
                    }
                    """;
        });
    }

    @Test
    void scenario1And2_createAndRetrieveProductsWithFiltering() throws Exception {
        String payload = """
                {
                  "sku": "SKU-TEST-100",
                  "name": "Smart Wi-Fi Plug",
                  "category": "ELECTRONICS",
                  "currentPrice": 19.99,
                  "stockLevel": 40,
                  "reorderThreshold": 15,
                  "demandVelocity": 2,
                  "costPrice": 7.50,
                  "supplierId": "SUP-ELEC-01"
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("SKU-TEST-100"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String id = created.get("id").asText();

        mockMvc.perform(get("/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Smart Wi-Fi Plug"))
                .andExpect(jsonPath("$.costPrice").value(7.50));

        mockMvc.perform(get("/products").param("category", "ELECTRONICS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(4))));
    }

    @Test
    void scenario3_4_5_orderCrossingThresholdGeneratesAsyncInventoryLowSuggestions() throws Exception {
        // PRD-001 starts at stock 45, threshold 20, velocity 3.
        // Place order of 30 -> stock becomes 15 (< 20), triggers INVENTORY_LOW asynchronously.
        mockMvc.perform(post("/products/PRD-001/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\": 30}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockLevel").value(15))
                .andExpect(jsonPath("$.demandVelocity").value(33));

        waitForAsyncCompletion();

        List<PricingSuggestion> pricing = pricingSuggestionRepository.findByProductIdOrderByCreatedAtDesc("PRD-001");
        List<ReorderSuggestion> reorders = reorderSuggestionRepository.findByProductIdOrderByCreatedAtDesc("PRD-001");

        assertTrue(pricing.stream().anyMatch(s -> s.getTriggerReason() == TriggerReason.INVENTORY_LOW
                && s.getStatus() == SuggestionStatus.PENDING));
        assertTrue(reorders.stream().anyMatch(s -> s.getTriggerReason() == TriggerReason.INVENTORY_LOW
                && s.getStatus() == SuggestionStatus.PENDING));

        Product updated = productRepository.findById("PRD-001").orElseThrow();
        assertEquals(ProductStatus.PRICE_REVIEW_PENDING, updated.getStatus());
    }

    @Test
    void scenario6_demandSpikeTriggersRecommendationsAsynchronously() throws Exception {
        // PRD-008 (Hoodie, APPAREL): stock 11, threshold 12, velocity 15.
        // Peer APPAREL avg = (12 + 2) / 2 = 7.0 -> 3x = 21.0.
        // Order of 8 units -> stock 3, velocity 23 (> 21.0) -> triggers BOTH INVENTORY_LOW and DEMAND_SPIKE!
        mockMvc.perform(post("/products/PRD-008/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\": 8}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockLevel").value(3))
                .andExpect(jsonPath("$.demandVelocity").value(23));

        waitForAsyncCompletion();

        List<PricingSuggestion> pricing = pricingSuggestionRepository.findByProductIdOrderByCreatedAtDesc("PRD-008");
        List<ReorderSuggestion> reorders = reorderSuggestionRepository.findByProductIdOrderByCreatedAtDesc("PRD-008");

        assertTrue(pricing.stream().anyMatch(s -> s.getTriggerReason() == TriggerReason.DEMAND_SPIKE));
        assertTrue(reorders.stream().anyMatch(s -> s.getTriggerReason() == TriggerReason.DEMAND_SPIKE));
    }

    @Test
    void scenario7_8_9_acceptAndRejectPricingAndReorderSuggestions() throws Exception {
        // Switch to RULE_BASED so deterministic price is predictable
        mockMvc.perform(put("/strategies/active")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"strategy\": \"RULE_BASED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeStrategy").value("RULE_BASED"));

        // Generate manual pricing suggestion on PRD-007 (stock 18 < 25, price 44.99 -> +10% = 49.49)
        MvcResult priceSuggestRes = mockMvc.perform(post("/products/PRD-007/suggest-pricing"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recommendedPrice").value(49.49))
                .andExpect(jsonPath("$.direction").value("INCREASE"))
                .andReturn();
        long pricingId = objectMapper.readTree(priceSuggestRes.getResponse().getContentAsString()).get("id").asLong();

        // Scenario 7: Accept pricing suggestion updates Product.currentPrice and returns status to ACTIVE
        mockMvc.perform(patch("/pricing-suggestions/{id}", pricingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"ACCEPTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        Product prd007 = productRepository.findById("PRD-007").orElseThrow();
        assertEquals(new BigDecimal("49.49"), prd007.getCurrentPrice());
        assertEquals(ProductStatus.ACTIVE, prd007.getStatus());

        mockMvc.perform(get("/products/PRD-007/price-history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[2].price").value(49.49));

        // Validating state transition: second PATCH on same suggestion returns 409 Conflict
        mockMvc.perform(patch("/pricing-suggestions/{id}", pricingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"REJECTED\"}"))
                .andExpect(status().isConflict());

        // Scenario 8: Reject pricing suggestion leaves currentPrice unchanged
        MvcResult secondPriceRes = mockMvc.perform(post("/products/PRD-007/suggest-pricing"))
                .andExpect(status().isCreated())
                .andReturn();
        long secondPricingId = objectMapper.readTree(secondPriceRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/pricing-suggestions/{id}", secondPricingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"REJECTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        Product prd007AfterReject = productRepository.findById("PRD-007").orElseThrow();
        assertEquals(new BigDecimal("49.49"), prd007AfterReject.getCurrentPrice());

        // Scenario 9: Accept reorder suggestion on OUT_OF_STOCK PRD-006 increases stock and activates product
        MvcResult reorderRes = mockMvc.perform(post("/products/PRD-006/suggest-reorder"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recommendedQuantity").value(45))
                .andReturn();
        long reorderId = objectMapper.readTree(reorderRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/reorder-suggestions/{id}", reorderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"ACCEPTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        Product prd006 = productRepository.findById("PRD-006").orElseThrow();
        assertEquals(45, prd006.getStockLevel());
        assertEquals(ProductStatus.ACTIVE, prd006.getStatus());
    }

    @Test
    void scenario10_duplicatePendingSuggestionsArePrevented() throws Exception {
        // Trigger INVENTORY_LOW twice on PRD-007 via stock PATCH and order
        mockMvc.perform(patch("/products/PRD-007/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stockLevel\": 10}"))
                .andExpect(status().isOk());

        waitForAsyncCompletion();

        mockMvc.perform(post("/products/PRD-007/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\": 2}"))
                .andExpect(status().isOk());

        waitForAsyncCompletion();

        // Direct duplicate call as well
        recommendationService.generateAsyncRecommendations("PRD-007", TriggerReason.INVENTORY_LOW, 4.0);

        long pendingLowPricing = pricingSuggestionRepository.findByProductIdOrderByCreatedAtDesc("PRD-007").stream()
                .filter(s -> s.getTriggerReason() == TriggerReason.INVENTORY_LOW && s.getStatus() == SuggestionStatus.PENDING)
                .count();
        long pendingLowReorder = reorderSuggestionRepository.findByProductIdOrderByCreatedAtDesc("PRD-007").stream()
                .filter(s -> s.getTriggerReason() == TriggerReason.INVENTORY_LOW && s.getStatus() == SuggestionStatus.PENDING)
                .count();

        assertEquals(1, pendingLowPricing);
        assertEquals(1, pendingLowReorder);
    }

    @Test
    void scenario11_aiFailureTriggersRuleBasedFallback() throws Exception {
        // Simulate Gemini API failure (timeout / quota / invalid response)
        when(llmGateway.callLLM(anyString()))
                .thenThrow(new LLMIntegrationException("Simulated 429 Quota Exceeded"));

        // Ensure AI_POWERED is active
        mockMvc.perform(put("/strategies/active")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"strategy\": \"AI_POWERED\"}"))
                .andExpect(status().isOk());

        // Trigger async loop on PRD-007 (stock 18 < 25)
        mockMvc.perform(patch("/products/PRD-007/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stockLevel\": 12}"))
                .andExpect(status().isOk());

        waitForAsyncCompletion();

        List<PricingSuggestion> pricing = pricingSuggestionRepository.findByProductIdOrderByCreatedAtDesc("PRD-007");
        List<ReorderSuggestion> reorders = reorderSuggestionRepository.findByProductIdOrderByCreatedAtDesc("PRD-007");

        assertFalse(pricing.isEmpty());
        assertFalse(reorders.isEmpty());
        assertTrue(pricing.get(0).getStrategyUsed().contains("Fallback"));
        assertEquals(new BigDecimal("49.49"), pricing.get(0).getRecommendedPrice());
        assertEquals(63, reorders.get(0).getRecommendedQuantity());
    }

    @Test
    void scenario12_strategySwitchingWorksAtRuntimeWithoutRestart() throws Exception {
        // 1. Active is AI_POWERED -> verify AI recommendation (59.99)
        mockMvc.perform(get("/strategies/active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeStrategy").value("AI_POWERED"));

        mockMvc.perform(post("/products/PRD-005/suggest-pricing"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recommendedPrice").value(59.99))
                .andExpect(jsonPath("$.strategyUsed").value("AI_POWERED"));

        // 2. Switch to RULE_BASED at runtime -> PRD-005 (stock 22 >= 10, vel 4) gets HOLD (49.99)
        mockMvc.perform(put("/strategies/active")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"strategy\": \"RULE_BASED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeStrategy").value("RULE_BASED"));

        mockMvc.perform(post("/products/PRD-005/suggest-pricing"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recommendedPrice").value(49.99))
                .andExpect(jsonPath("$.direction").value("HOLD"))
                .andExpect(jsonPath("$.strategyUsed").value("RULE_BASED"));
    }

    @Test
    void dashboardAndStreamingEndpointsWork() throws Exception {
        mockMvc.perform(get("/dashboard/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProducts").value(8))
                .andExpect(jsonPath("$.activeStrategy").value("AI_POWERED"));

        mockMvc.perform(get("/inventory/alerts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lowStockProducts", hasSize(greaterThanOrEqualTo(3))));

        mockMvc.perform(get("/suggestions/pending"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pricingSuggestions", hasSize(greaterThanOrEqualTo(1))));

        mockMvc.perform(post("/products/PRD-001/suggest-pricing/stream"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/products/PRD-DOES-NOT-EXIST/suggest-pricing/stream"))
                .andExpect(status().isNotFound());
    }

    @Test
    void malformedJsonReturnsBadRequestAndRestockPreservesPriceReviewPending() throws Exception {
        mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\": \"INVALID_CATEGORY\"}"))
                .andExpect(status().isBadRequest());

        // PRD-003 starts in PRICE_REVIEW_PENDING with a PENDING pricing suggestion and stock=8.
        // Deplete stock to 0 -> OUT_OF_STOCK, then restock via PATCH /stock -> PRICE_REVIEW_PENDING must be preserved.
        mockMvc.perform(post("/products/PRD-003/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\": 8}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OUT_OF_STOCK"));

        mockMvc.perform(patch("/products/PRD-003/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stockLevel\": 25}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PRICE_REVIEW_PENDING"));
    }

    @Test
    void editAndAcceptPricingSuggestionWorkflowAndValidation() throws Exception {
        // PRD-005 starts at $49.99; mock AI recommends $59.99
        MvcResult suggestRes = mockMvc.perform(post("/products/PRD-005/suggest-pricing"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recommendedPrice").value(59.99))
                .andReturn();
        long suggestionId = objectMapper.readTree(suggestRes.getResponse().getContentAsString()).get("id").asLong();

        // Reject zero and negative approved prices (suggestion remains PENDING)
        mockMvc.perform(patch("/pricing-suggestions/{id}", suggestionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"ACCEPTED\", \"approvedPrice\": 0}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/pricing-suggestions/{id}", suggestionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"ACCEPTED\", \"approvedPrice\": -12.50}"))
                .andExpect(status().isBadRequest());

        // Reject unreasonable price changes (< 0.20x or > 5.00x of $49.99)
        mockMvc.perform(patch("/pricing-suggestions/{id}", suggestionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"ACCEPTED\", \"approvedPrice\": 5.00}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/pricing-suggestions/{id}", suggestionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"ACCEPTED\", \"approvedPrice\": 500.00}"))
                .andExpect(status().isBadRequest());

        // Reject approvedPrice when status is REJECTED
        mockMvc.perform(patch("/pricing-suggestions/{id}", suggestionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"REJECTED\", \"approvedPrice\": 52.00}"))
                .andExpect(status().isBadRequest());

        // Accept with merchant-edited price $52.00
        mockMvc.perform(patch("/pricing-suggestions/{id}", suggestionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"ACCEPTED\", \"approvedPrice\": 52.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.recommendedPrice").value(59.99))
                .andExpect(jsonPath("$.merchantApprovedPrice").value(52.00));

        // Verify original AI recommendation preserved and Product updated to merchant price
        PricingSuggestion saved = pricingSuggestionRepository.findById(suggestionId).orElseThrow();
        assertEquals(new BigDecimal("59.99"), saved.getRecommendedPrice());
        assertEquals(new BigDecimal("52.00"), saved.getMerchantApprovedPrice());
        assertEquals(SuggestionStatus.ACCEPTED, saved.getStatus());

        Product prd005 = productRepository.findById("PRD-005").orElseThrow();
        assertEquals(new BigDecimal("52.00"), prd005.getCurrentPrice());
        assertEquals(ProductStatus.ACTIVE, prd005.getStatus());

        mockMvc.perform(get("/products/PRD-005/price-history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[1].price").value(52.00));

        // Verify accepting without approvedPrice still applies AI-recommended price
        MvcResult secondSuggestRes = mockMvc.perform(post("/products/PRD-005/suggest-pricing"))
                .andExpect(status().isCreated())
                .andReturn();
        long secondId = objectMapper.readTree(secondSuggestRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(patch("/pricing-suggestions/{id}", secondId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"ACCEPTED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendedPrice").value(59.99))
                .andExpect(jsonPath("$.merchantApprovedPrice").value(59.99));

        Product prd005AfterAiAccept = productRepository.findById("PRD-005").orElseThrow();
        assertEquals(new BigDecimal("59.99"), prd005AfterAiAccept.getCurrentPrice());
    }

    private void waitForAsyncCompletion() throws InterruptedException {
        Thread.sleep(600);
    }
}
