package com.dairyfarm.scheduler;

import com.dairyfarm.enums.*;
import com.dairyfarm.repository.OrderRepository;
import com.dairyfarm.serviceimpl.OrderWorkflow;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;

@Component
public class PaymentExpiryScheduler {
    @Autowired private Clock clock;
    @Autowired private OrderRepository orders;
    @Autowired private OrderWorkflow workflow;

    @Scheduled(cron = "${app.schedule.expiration}", zone = "Asia/Kolkata")
    public void releaseReservations() {
        for (Long id : orders.expired(OrderStatus.PENDING_PAYMENT, clock.instant()))
            workflow.expire(id);
    }
}
