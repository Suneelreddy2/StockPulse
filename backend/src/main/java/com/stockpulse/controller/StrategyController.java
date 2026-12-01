package com.stockpulse.controller;

import com.stockpulse.ai.LLMGateway;
import com.stockpulse.dto.StrategyStatusResponse;
import com.stockpulse.dto.StrategySwitchRequest;
import com.stockpulse.enums.StrategyMode;
import com.stockpulse.strategy.StrategyRegistry;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;

@RestController
@RequestMapping("/strategies")
public class StrategyController {

    private final StrategyRegistry strategyRegistry;
    private final LLMGateway llmGateway;

    public StrategyController(StrategyRegistry strategyRegistry, LLMGateway llmGateway) {
        this.strategyRegistry = strategyRegistry;
        this.llmGateway = llmGateway;
    }

    @GetMapping("/active")
    public ResponseEntity<StrategyStatusResponse> getActiveStrategy() {
        return ResponseEntity.ok(buildStatusResponse());
    }

    @PutMapping("/active")
    public ResponseEntity<StrategyStatusResponse> switchStrategyPut(
            @Valid @RequestBody StrategySwitchRequest request) {
        strategyRegistry.setActiveMode(request.strategy());
        return ResponseEntity.ok(buildStatusResponse());
    }

    @PatchMapping("/active")
    public ResponseEntity<StrategyStatusResponse> switchStrategyPatch(
            @Valid @RequestBody StrategySwitchRequest request) {
        strategyRegistry.setActiveMode(request.strategy());
        return ResponseEntity.ok(buildStatusResponse());
    }

    private StrategyStatusResponse buildStatusResponse() {
        return new StrategyStatusResponse(
                strategyRegistry.getActiveMode(),
                Arrays.asList(StrategyMode.values()),
                llmGateway.getProvider(),
                llmGateway.getModel(),
                llmGateway.isApiKeyConfigured()
        );
    }
}
