package com.dairyfarm;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.junit.jupiter.api.Test;

import java.util.concurrent.*;

class CheckoutTest extends ApiTestSupport {
    @Test
    void snapshotOwnershipAndSingleRelease() throws Exception {
        String user = customer(), admin = admin(), other = customer();
        long product = product(admin, 4);
        String body = cart(user, product, 3);
        send("POST", "/orders/place", user, body.replace("CASH_ON_DELIVERY", "UPI"), 503);
        api("PATCH", "/admin/products/" + product + "/price", admin, "{\"price\":60}");
        var order = api("POST", "/orders/place", user, body);
        assertEquals(180, order.get("totalAmount").asInt());
        assertEquals(0, api("GET", "/cart", user, null).get("items").size());
        String path = "/orders/" + order.get("orderId");
        assertEquals(1, stock(product));
        api("PATCH", "/admin/products/" + product + "/price", admin, "{\"price\":70}");
        assertEquals(180, api("GET", path, user, null).get("totalAmount").asInt());
        send("GET", path, other, null, 404);
        send("PATCH", path + "/cancel", other, null, 404);
        api("PATCH", path + "/cancel", user, null);
        send("PATCH", path + "/cancel", user, null, 400);
        assertEquals(4, stock(product));
        assertEquals(2, api("GET", path + "/track", user, null).get("history").size());
    }

    @Test
    void twoCustomersCompeteForLastUnit() throws Exception {
        long product = product(admin(), 1);
        String a = customer(), b = customer();
        String first = cart(a, product, 1), second = cart(b, product, 1);
        var pool = Executors.newFixedThreadPool(2);
        var barrier = new CyclicBarrier(2);
        try {
            Future<Integer> aResult = pool.submit(() -> buy(barrier, a, first));
            Future<Integer> bResult = pool.submit(() -> buy(barrier, b, second));
            int x = aResult.get(20, TimeUnit.SECONDS), y = bResult.get(20, TimeUnit.SECONDS);
            assertTrue((x == 200 && y == 400) || (x == 400 && y == 200), x + " and " + y);
            assertEquals(0, stock(product));
        } finally {
            pool.shutdownNow();
        }
    }

    private int buy(CyclicBarrier barrier, String token, String body) throws Exception {
        barrier.await(5, TimeUnit.SECONDS);
        return mvc.perform(
                        post("/api/orders/place")
                                .header("Authorization", "Bearer " + token)
                                .contentType("application/json")
                                .content(body))
                .andReturn()
                .getResponse()
                .getStatus();
    }
}
