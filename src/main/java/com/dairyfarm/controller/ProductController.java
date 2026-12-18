package com.dairyfarm.controller;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.service.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Product APIs")
public class ProductController {
    @Autowired private ProductService productService;

    @Operation(summary = "List products, optionally by price")
    @GetMapping("/products")
    public ResponseEntity<Page<ProductResponse>> getAllProducts(
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(productService.getAllProducts(minPrice, maxPrice, page, size));
    }

    @Operation(summary = "Find a product")
    @GetMapping("/products/{id}")
    public ResponseEntity<ProductResponse> getProductById(@PathVariable Long id) {
        return ResponseEntity.ok(productService.getProductById(id));
    }

    @Operation(summary = "List active products with unexpired stock")
    @GetMapping("/products/available")
    public ResponseEntity<Page<ProductResponse>> getAvailableProducts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(productService.getAvailableProducts(page, size));
    }

    @Operation(summary = "Browse a category")
    @GetMapping("/products/category/{categoryId}")
    public ResponseEntity<Page<ProductResponse>> getProductsByCategory(
            @PathVariable Long categoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(productService.getProductsByCategory(categoryId, page, size));
    }

    @Operation(summary = "Filter by name, category, price and stock")
    @GetMapping("/products/search")
    public ResponseEntity<Page<ProductResponse>> searchProducts(
            @RequestParam(defaultValue = "") String name,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "false") boolean available,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(
                productService.searchProducts(
                        name, categoryId, minPrice, maxPrice, available, page, size));
    }

    @Operation(summary = "Create a product")
    @PostMapping("/admin/products")
    public ResponseEntity<ProductResponse> addProduct(@Valid @RequestBody ProductRequest request) {
        return ResponseEntity.ok(productService.addProduct(request));
    }

    @Operation(summary = "Replace product details and set stock")
    @PutMapping("/admin/products/{id}")
    public ResponseEntity<ProductResponse> updateProduct(
            @PathVariable Long id, @Valid @RequestBody ProductRequest request) {
        return ResponseEntity.ok(productService.updateProduct(id, request));
    }

    @Operation(summary = "Deactivate a product and retain history")
    @DeleteMapping("/admin/products/{id}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> deleteProduct(@PathVariable Long id) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Update product price")
    @PatchMapping("/admin/products/{id}/price")
    public ResponseEntity<ProductResponse> updatePrice(
            @PathVariable Long id, @Valid @RequestBody PriceRequest request) {
        return ResponseEntity.ok(productService.updatePrice(id, request));
    }

    @Operation(summary = "Update product stock")
    @PatchMapping("/admin/products/{id}/stock")
    public ResponseEntity<ProductResponse> updateStock(
            @PathVariable Long id, @Valid @RequestBody StockRequest request) {
        return ResponseEntity.ok(productService.updateStock(id, request));
    }

    @Operation(summary = "Update product availability")
    @PatchMapping("/admin/products/{id}/availability")
    public ResponseEntity<ProductResponse> updateAvailability(
            @PathVariable Long id, @Valid @RequestBody AvailabilityRequest request) {
        return ResponseEntity.ok(productService.updateAvailability(id, request));
    }

    @Operation(summary = "Receive a dated batch")
    @PostMapping("/admin/products/{id}/batches")
    public ResponseEntity<BatchResponse> addBatch(
            @PathVariable Long id, @Valid @RequestBody BatchRequest request) {
        return ResponseEntity.ok(productService.addBatch(id, request));
    }

    @Operation(summary = "Inspect batch inventory")
    @GetMapping("/admin/products/{id}/batches")
    public ResponseEntity<List<BatchResponse>> getBatches(@PathVariable Long id) {
        return ResponseEntity.ok(productService.getBatches(id));
    }

    @Operation(summary = "Inspect expired units")
    @GetMapping("/admin/products/expired")
    public ResponseEntity<List<BatchResponse>> getExpiredProducts() {
        return ResponseEntity.ok(productService.getExpiredProducts());
    }

    @Operation(summary = "Inspect low stock")
    @GetMapping("/admin/products/low-stock")
    public ResponseEntity<List<ProductResponse>> getLowStockProducts() {
        return ResponseEntity.ok(productService.getLowStockProducts());
    }

    @Operation(summary = "Correct dates on an unused batch before it expires")
    @PatchMapping("/admin/products/{id}/batches/{batchId}")
    public ResponseEntity<BatchResponse> correctBatchDates(
            @PathVariable Long id,
            @PathVariable Long batchId,
            @Valid @RequestBody BatchDatesRequest request) {
        return ResponseEntity.ok(productService.correctBatchDates(id, batchId, request));
    }
}
