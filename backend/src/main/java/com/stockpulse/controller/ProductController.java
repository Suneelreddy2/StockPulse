package com.stockpulse.controller;

import com.stockpulse.dto.*;
import com.stockpulse.enums.Category;
import com.stockpulse.enums.ProductStatus;
import com.stockpulse.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody CreateProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.createProduct(request));
    }

    @GetMapping
    public ResponseEntity<List<ProductResponse>> listProducts(
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(required = false) Category category) {
        return ResponseEntity.ok(productService.listProducts(status, category));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> getProduct(@PathVariable String id) {
        return ResponseEntity.ok(productService.getProduct(id));
    }

    @GetMapping("/{id}/price-history")
    public ResponseEntity<List<PriceHistoryResponse>> getPriceHistory(@PathVariable String id) {
        return ResponseEntity.ok(productService.getPriceHistory(id));
    }

    @PatchMapping("/{id}/stock")
    public ResponseEntity<ProductResponse> updateStock(
            @PathVariable String id,
            @Valid @RequestBody UpdateStockRequest request) {
        return ResponseEntity.ok(productService.updateStock(id, request));
    }

    @PostMapping("/{id}/orders")
    public ResponseEntity<ProductResponse> simulateOrder(
            @PathVariable String id,
            @Valid @RequestBody(required = false) SimulateOrderRequest request) {
        return ResponseEntity.ok(productService.simulateOrder(id, request));
    }
}
