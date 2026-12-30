package com.dairyfarm;

import static org.junit.jupiter.api.Assertions.*;

import com.dairyfarm.repository.ProductBatchRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Clock;
import java.time.LocalDate;

class FeaturesTest extends ApiTestSupport {
    @Autowired Clock clock;
    @Autowired ProductBatchRepository batches;

    @Test
    void couponsWishlistNotificationsAndProduction() throws Exception {
        String admin = admin(), user = customer();
        long product = product(admin, 4);
        LocalDate today = LocalDate.now(clock);
        api(
                "POST",
                "/admin/coupons",
                admin,
                """
{"code":"MILK10","discountType":"PERCENTAGE","discountValue":10,"minimumOrderAmount":10,
"expiryDate":"%s","usageLimit":1}
"""
                        .formatted(today));
        api("POST", "/wishlist/" + product, user, null);
        assertEquals(1, api("GET", "/wishlist", user, null).size());
        send("DELETE", "/wishlist/" + product, user, null, 204);
        String body = cart(user, product, 1).replace("}", ",\"couponCode\":\"milk10\"}");
        var preview = api("POST", "/orders/preview", user, body);
        assertEquals(46.80, preview.get("totalAmount").asDouble(), 0.001);
        var result = api("POST", "/orders/place", user, body);
        assertEquals(46.80, result.get("totalAmount").asDouble(), 0.001);
        cart(user, product, 1);
        send("POST", "/orders/place", user, body, 400);
        assertEquals(3, stock(product));
        api("PATCH", "/orders/" + result.get("orderId") + "/cancel", user, null);
        api("POST", "/orders/place", user, body);
        assertTrue(api("GET", "/notifications", user, null).at("/page/totalElements").asInt() > 0);
        api(
                "POST",
                "/admin/production",
                admin,
                """
{"productionDate":"%s","cowMilkLitres":32.5,"buffaloMilkLitres":4.5,"wastedLitres":1}
"""
                        .formatted(today));
        assertEquals(36, api("GET", "/admin/production", admin, null).at("/0/netLitres").asInt());
    }

    @Test
    void expiryFirstWithStockRevalidation() throws Exception {
        String admin = admin(), user = customer();
        long product = product(admin, 0);
        String path = "/admin/products/" + product;
        LocalDate today = LocalDate.now(clock);
        for (int days : new int[] {5, 1})
            api(
                    "POST",
                    path + "/batches",
                    admin,
                    """
                    {"quantity":2,"manufacturingDate":"%s","expiryDate":"%s"}
                    """
                            .formatted(today, today.plusDays(days)));
        String checkout = cart(user, product, 1);
        api("PATCH", path + "/availability", admin, "{\"available\":false}");
        send("POST", "/orders/place", user, checkout, 400);
        send("POST", "/cart/add", user, "{\"productId\":" + product + ",\"quantity\":1}", 400);
        api("PATCH", path + "/availability", admin, "{\"available\":true}");
        api("POST", "/orders/place", user, checkout);
        var result = api("GET", path + "/batches", admin, null);
        assertEquals(1, result.at("/0/quantity").asInt());
        assertEquals(2, result.at("/1/quantity").asInt());
        for (var batch : batches.findByProductProductIdOrderByExpiryDateAscBatchIdAsc(product)) {
            batch.setManufacturingDate(today.minusDays(3));
            batch.setExpiryDate(today.minusDays(1));
            batches.save(batch);
        }
        assertEquals(0, stock(product));
        send("POST", "/cart/add", user, "{\"productId\":" + product + ",\"quantity\":1}", 400);
    }

    @Test
    void addressCartAndPasswordOwnership() throws Exception {
        String a = customer(), b = customer();
        long address = address(a);
        send("DELETE", "/addresses/" + address, b, null, 404);
        send("POST", "/reviews", a, "{\"productId\":1,\"rating\":5}", 403);
        var cart = api("POST", "/cart/add", a, "{\"productId\":1,\"quantity\":1}");
        String path = "/cart/" + cart.at("/items/0/itemId").asLong();
        send("PUT", path, b, "{\"quantity\":2}", 404);
        assertEquals(2, api("PUT", path, a, "{\"quantity\":2}").at("/items/0/quantity").asInt());
        send("DELETE", path, a, null, 204);
        String email = api("GET", "/users/profile", a, null).get("email").asText();
        send(
                "PUT",
                "/users/change-password",
                a,
                """
{"currentPassword":"CustomerPass1","newPassword":"NewPassword1","confirmPassword":"NewPassword1"}
""",
                204);
        send("GET", "/users/profile", a, null, 401);
        assertFalse(login(email, "NewPassword1").isEmpty());
    }
}
