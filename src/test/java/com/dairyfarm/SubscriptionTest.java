package com.dairyfarm;

import static org.junit.jupiter.api.Assertions.*;

import com.dairyfarm.scheduler.SubscriptionScheduler;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Clock;
import java.time.LocalDate;

class SubscriptionTest extends ApiTestSupport {
    @Autowired SubscriptionScheduler scheduler;
    @Autowired Clock clock;

    @Test
    void pausedSkippedAndRepeatedRuns() throws Exception {
        String user = customer();
        long product = product(admin(), 6);
        LocalDate today = LocalDate.now(clock);
        var result =
                api(
                        "POST",
                        "/subscriptions",
                        user,
                        """
{"productId":%d,"quantity":2,"addressId":%d,"subscriptionType":"ALTERNATE_DAY",
 "startDate":"%s","endDate":"%s","deliverySlot":"MORNING"}
"""
                                .formatted(product, address(user), today, today.plusDays(4)));
        assertEquals(312, result.get("estimatedRemainingCost").asInt());
        String path = "/subscriptions/" + result.get("subscriptionId");
        api("PATCH", path + "/pause", user, null);
        scheduler.generateOrders();
        assertEquals(6, stock(product));
        api("PATCH", path + "/resume", user, null);
        api("PATCH", path + "/skip", user, "{\"deliveryDate\":\"" + today.plusDays(2) + "\"}");
        scheduler.generateOrders();
        scheduler.generateOrders();
        assertEquals(4, stock(product));
        var orders = api("GET", "/orders/my-orders", user, null);
        assertEquals(1, orders.at("/page/totalElements").asInt());
        assertEquals("CASH_ON_DELIVERY", orders.at("/content/0/paymentMethod").asText());
        var subscriptions = api("GET", "/subscriptions/my-subscriptions", user, null);
        assertEquals(
                today.plusDays(4).toString(),
                subscriptions.at("/content/0/nextDeliveryDate").asText());
        api("PATCH", path + "/renew", user, "{\"endDate\":\"" + today.plusDays(8) + "\"}");
        api("PATCH", path + "/cancel", user, null);
        send("PATCH", path + "/resume", user, null, 400);
    }
}
