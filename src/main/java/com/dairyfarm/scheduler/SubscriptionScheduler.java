package com.dairyfarm.scheduler;

import com.dairyfarm.enums.*;
import com.dairyfarm.repository.SubscriptionRepository;
import com.dairyfarm.service.SubscriptionService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

@Component
public class SubscriptionScheduler {
    private static final Logger log = LoggerFactory.getLogger(SubscriptionScheduler.class);
    @Autowired private SubscriptionRepository subscriptions;
    @Autowired private SubscriptionService service;
    @Autowired private Clock clock;

    @Scheduled(cron = "${app.schedule.subscriptions}", zone = "Asia/Kolkata")
    public void generateOrders() {
        LocalDate today = LocalDate.now(clock);
        for (Long id : subscriptions.due(SubscriptionStatus.ACTIVE, today)) {
            try {
                // Each subscription gets its own transaction. A stock failure can retry today.
                service.generateOrder(id, today);
            } catch (RuntimeException e) {
                log.warn("Subscription {} could not run ({})", id, e.getClass().getSimpleName());
            }
        }
    }
}
