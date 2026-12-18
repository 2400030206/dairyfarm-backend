package com.dairyfarm.serviceimpl;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.exception.ResourceNotFoundException;
import com.dairyfarm.repository.*;
import com.dairyfarm.service.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class ProductServiceImpl implements ProductService {
    @Autowired private ProductRepository products;

    @Autowired private CategoryRepository categories;

    @Autowired private ProductBatchRepository batches;

    @Autowired private BatchAllocationRepository allocations;

    @Autowired private Inventory inventory;

    @Autowired private Clock clock;

    @Value("${app.stock.threshold}")
    private int threshold;

    @Override
    public ProductResponse addProduct(ProductRequest request) {
        Product product = new Product();
        product.setCreatedAt(clock.instant());
        return save(product, request);
    }

    @Override
    public ProductResponse updateProduct(Long id, ProductRequest request) {
        return save(inventory.lock(id), request);
    }

    private ProductResponse save(Product product, ProductRequest request) {
        product.setCategory(
                categories
                        .findById(request.getCategoryId())
                        .orElseThrow(() -> new ResourceNotFoundException("Category")));
        product.setProductName(request.getProductName().trim());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setUnit(request.getUnit().trim());
        product.setImageUrl(request.getImageUrl());
        product.setAvailable(request.getAvailable());
        products.save(product);
        inventory.setStock(product, request.getStockQuantity(), request.getExpiryDate());
        return response(product);
    }

    @Override
    public void deleteProduct(Long id) {
        updateAvailability(id, new AvailabilityRequest(false));
    }

    @Override
    public ProductResponse updatePrice(Long id, PriceRequest request) {
        Product product = inventory.lock(id);
        product.setPrice(request.getPrice());
        product.setUpdatedAt(clock.instant());
        return response(product);
    }

    @Override
    public ProductResponse updateAvailability(Long id, AvailabilityRequest request) {
        Product product = inventory.lock(id);
        product.setAvailable(request.getAvailable());
        product.setUpdatedAt(clock.instant());
        return response(product);
    }

    @Override
    public ProductResponse updateStock(Long id, StockRequest request) {
        Product product = inventory.lock(id);
        if ((request.getStockQuantity() == null) == (request.getAddQuantity() == null)) {
            throw new ApiException("Supply either stockQuantity or addQuantity");
        }
        int target =
                request.getStockQuantity() == null
                        ? inventory.count(product) + request.getAddQuantity()
                        : request.getStockQuantity();
        inventory.setStock(product, target, request.getExpiryDate());
        return response(product);
    }

    @Override
    public BatchResponse addBatch(Long id, BatchRequest request) {
        return batchResponse(
                inventory.add(
                        inventory.lock(id),
                        request.getQuantity(),
                        request.getManufacturingDate(),
                        request.getExpiryDate()));
    }

    @Override
    public List<BatchResponse> getBatches(Long id) {
        List<BatchResponse> result = new ArrayList<>();
        for (ProductBatch b : batches.findByProductProductIdOrderByExpiryDateAscBatchIdAsc(id))
            result.add(batchResponse(b));
        return result;
    }

    @Override
    public List<BatchResponse> getExpiredProducts() {
        List<BatchResponse> result = new ArrayList<>();
        for (ProductBatch b :
                batches.findByExpiryDateBeforeAndQuantityGreaterThan(LocalDate.now(clock), 0))
            result.add(batchResponse(b));
        return result;
    }

    private BatchResponse batchResponse(ProductBatch b) {
        return new BatchResponse(
                b.getBatchId(),
                b.getProduct().getProductId(),
                b.getQuantity(),
                b.getManufacturingDate(),
                b.getExpiryDate(),
                b.getExpiryDate().isBefore(LocalDate.now(clock)));
    }

    @Override
    public ProductResponse getProductById(Long id) {
        return response(
                products.findById(id).orElseThrow(() -> new ResourceNotFoundException("Product")));
    }

    @Override
    public Page<ProductResponse> getAllProducts(
            BigDecimal minPrice, BigDecimal maxPrice, int page, int size) {
        return searchProducts("", null, minPrice, maxPrice, false, page, size);
    }

    @Override
    public Page<ProductResponse> getAvailableProducts(int page, int size) {
        return searchProducts("", null, null, null, true, page, size);
    }

    @Override
    public Page<ProductResponse> getProductsByCategory(Long categoryId, int page, int size) {
        return searchProducts("", categoryId, null, null, false, page, size);
    }

    @Override
    public Page<ProductResponse> searchProducts(
            String name,
            Long categoryId,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            boolean available,
            int page,
            int size) {
        if (minPrice == null) minPrice = BigDecimal.ZERO;
        if (maxPrice == null) maxPrice = new BigDecimal("999999999999.99");
        if (minPrice.signum() < 0 || maxPrice.compareTo(minPrice) < 0)
            throw new ApiException("Invalid price range");
        return products.search(
                        categoryId,
                        name,
                        minPrice,
                        maxPrice,
                        available,
                        LocalDate.now(clock),
                        Pages.of(page, size, "productId"))
                .map(this::response);
    }

    @Override
    public List<ProductResponse> getLowStockProducts() {
        List<ProductResponse> result = new ArrayList<>();
        for (Product p : products.lowStock(LocalDate.now(clock), threshold))
            result.add(response(p));
        return result;
    }

    private ProductResponse response(Product p) {
        Category c = p.getCategory();
        return new ProductResponse(
                p.getProductId(),
                p.getProductName(),
                p.getDescription(),
                new CategoryResponse(c.getCategoryId(), c.getCategoryName()),
                p.getPrice(),
                inventory.count(p),
                p.getUnit(),
                p.getImageUrl(),
                p.isAvailable(),
                p.getCreatedAt(),
                p.getUpdatedAt());
    }

    @Override
    public BatchResponse correctBatchDates(Long id, Long batchId, BatchDatesRequest request) {
        Product product = inventory.lock(id);
        ProductBatch batch =
                batches.findById(batchId).orElseThrow(() -> new ResourceNotFoundException("Batch"));
        if (!batch.getProduct().getProductId().equals(id)) {
            throw new ResourceNotFoundException("Batch");
        }
        LocalDate today = LocalDate.now(clock);
        if (batch.getExpiryDate().isBefore(today) || allocations.existsByBatchBatchId(batchId)) {
            throw new ApiException("Cannot relabel expired or previously allocated stock");
        }
        if (request.getManufacturingDate().isAfter(today)
                || request.getExpiryDate().isBefore(request.getManufacturingDate())) {
            throw new ApiException("Check manufacturing and expiry dates");
        }
        batch.setManufacturingDate(request.getManufacturingDate());
        batch.setExpiryDate(request.getExpiryDate());
        inventory.refresh(product);
        inventory.checkExpiry(id);
        return batchResponse(batch);
    }
}
