package com.dairyfarm.service;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;

import org.springframework.data.domain.Page;

import java.math.BigDecimal;
import java.util.List;

public interface ProductService {
    ProductResponse addProduct(ProductRequest request);

    ProductResponse updateProduct(Long id, ProductRequest request);

    void deleteProduct(Long id);

    ProductResponse updatePrice(Long id, PriceRequest request);

    ProductResponse updateAvailability(Long id, AvailabilityRequest request);

    ProductResponse updateStock(Long id, StockRequest request);

    BatchResponse addBatch(Long id, BatchRequest request);

    BatchResponse correctBatchDates(Long id, Long batchId, BatchDatesRequest request);

    List<BatchResponse> getBatches(Long id);

    List<BatchResponse> getExpiredProducts();

    ProductResponse getProductById(Long id);

    Page<ProductResponse> getAllProducts(
            BigDecimal minPrice, BigDecimal maxPrice, int page, int size);

    Page<ProductResponse> getAvailableProducts(int page, int size);

    Page<ProductResponse> getProductsByCategory(Long categoryId, int page, int size);

    Page<ProductResponse> searchProducts(
            String name,
            Long categoryId,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            boolean available,
            int page,
            int size);

    List<ProductResponse> getLowStockProducts();
}
