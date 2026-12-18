package com.dairyfarm.scheduler;

import com.dairyfarm.repository.ProductRepository;
import com.dairyfarm.serviceimpl.Inventory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class InventoryScheduler {
    @Autowired private ProductRepository products;
    @Autowired private Inventory inventory;

    @Scheduled(cron = "${app.schedule.inventory}", zone = "Asia/Kolkata")
    public void updateStock() {
        for (Long id : products.ids()) inventory.checkExpiry(id);
    }
}
