package com.dairyfarm.serviceimpl;

import com.dairyfarm.entity.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.exception.ResourceNotFoundException;
import com.dairyfarm.repository.*;
import com.dairyfarm.service.*;
import com.dairyfarm.service.NotificationService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

// All stock writers first lock the product row. Batch quantities are the source of truth.
@Component
@Transactional
public class Inventory {
    @Autowired private ProductRepository products;
    @Autowired private ProductBatchRepository batches;
    @Autowired private NotificationService notifications;
    @Autowired private Clock clock;

    @Value("${app.stock.threshold}")
    private int threshold;

    public Product lock(Long id) {
        return products.lockById(id).orElseThrow(() -> new ResourceNotFoundException("Product"));
    }

    public int count(Product product) {
        return Math.toIntExact(batches.available(product.getProductId(), LocalDate.now(clock)));
    }

    public void check(Product product, int quantity, LocalDate date) {
        if (product.getPrice() == null || product.getPrice().signum() <= 0)
            throw new ApiException("Product price is unavailable");
        if (!product.isAvailable()) throw new ApiException("Product is unavailable");
        if (quantity < 1 || batches.available(product.getProductId(), date) < quantity) {
            throw new ApiException("Insufficient unexpired stock for " + product.getProductName());
        }
    }

    public void refresh(Product product) {
        int total = count(product);
        if (total <= threshold
                && (product.getStockQuantity() > threshold || product.getUpdatedAt() == null)) {
            notifications.alertAdmins(
                    "Low stock for " + product.getProductName() + " (" + total + ")");
        }
        product.setStockQuantity(total);
        product.setUpdatedAt(clock.instant());
    }

    public ProductBatch add(Product product, int quantity, LocalDate made, LocalDate expires) {
        LocalDate today = LocalDate.now(clock);
        if (quantity < 1
                || made.isAfter(today)
                || expires.isBefore(made)
                || expires.isBefore(today)) {
            throw new ApiException("Check batch quantity, manufacturing and expiry dates");
        }
        if (count(product) + (long) quantity > 10000000L) throw new ApiException("Too much stock");
        ProductBatch batch =
                batches.save(new ProductBatch(null, product, quantity, made, expires, false));
        refresh(product);
        return batch;
    }

    public void setStock(Product product, int target, LocalDate expiry) {
        int delta = target - count(product);
        LocalDate today = LocalDate.now(clock);
        if (delta > 0) {
            // Without a declared shelf life new units are only offered today.
            add(product, delta, today, expiry == null ? today : expiry);
        } else if (delta < 0) {
            remove(product, -delta, today);
        } else {
            refresh(product);
        }
    }

    public Map<ProductBatch, Integer> remove(Product product, int quantity, LocalDate date) {
        Map<ProductBatch, Integer> removed = new LinkedHashMap<>();
        for (ProductBatch batch :
                batches.findByProductProductIdOrderByExpiryDateAscBatchIdAsc(
                        product.getProductId())) {
            if (batch.getExpiryDate().isBefore(date) || batch.getQuantity() == 0) continue;
            int units = Math.min(quantity, batch.getQuantity());
            batch.setQuantity(batch.getQuantity() - units);
            removed.put(batch, units);
            quantity -= units;
            if (quantity == 0) break;
        }
        if (quantity != 0) throw new ApiException("Insufficient unexpired stock");
        refresh(product);
        return removed;
    }

    public void checkExpiry(Long productId) {
        Product product = lock(productId);
        for (ProductBatch batch :
                batches.findByProductProductIdOrderByExpiryDateAscBatchIdAsc(productId)) {
            if (!batch.isExpiryNotified()
                    && batch.getQuantity() > 0
                    && batch.getExpiryDate().isBefore(LocalDate.now(clock))) {
                notifications.alertAdmins(
                        product.getProductName() + " batch " + batch.getBatchId() + " expired");
                batch.setExpiryNotified(true);
            }
        }
        if (count(product) != product.getStockQuantity()) refresh(product);
    }
}
