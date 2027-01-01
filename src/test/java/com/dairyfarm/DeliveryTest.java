package com.dairyfarm;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DeliveryTest extends ApiTestSupport {
    @Test
    void codCollectionAndTracking() throws Exception {
        String user = customer(), admin = admin();
        long product = product(admin, 5);
        String request = cart(user, product, 2).replace("}", ",\"checkoutId\":\"" + java.util.UUID.randomUUID() + "\"}");
        var order = api("POST", "/orders/cod", user, request);
        assertEquals("CONFIRMED", order.path("orderStatus").asText());
        assertEquals("COD_PENDING", order.path("paymentStatus").asText());
        send("POST", "/orders/cod", user, request, 409);
        assertEquals(3, stock(product));
        long id = order.get("orderId").asLong();
        String path = "/admin/orders/" + id;
        send("PATCH", path + "/status", admin, "{\"orderStatus\":\"DELIVERED\"}", 400);
        send("PATCH", path + "/confirm-cod", admin, null, 400);
        for (String status : new String[] {"PACKED"}) {
            api("PATCH", path + "/status", admin, "{\"orderStatus\":\"" + status + "\"}");
        }
        send("PATCH", "/orders/" + id + "/cancel", user, null, 400);
        var delivery =
                api(
                        "POST",
                        "/admin/deliveries",
                        admin,
                        """
{"orderId":%d,"deliveryPersonName":"Dinesh","deliveryPersonPhone":"9876543210"}
"""
                                .formatted(id));
        String update = "/admin/deliveries/" + delivery.get("deliveryId") + "/status";
        api("PATCH", update, admin, "{\"deliveryStatus\":\"OUT_FOR_DELIVERY\"}");
        String done = "{\"deliveryStatus\":\"DELIVERED\"}";
        send("PATCH", update, admin, done, 400);
        send("PATCH", path + "/confirm-cod", user, null, 403);
        api("PATCH", path + "/confirm-cod", admin, null);
        api("PATCH", update, admin, done);
        var tracking = api("GET", "/orders/" + id + "/track", user, null);
        assertEquals("DELIVERED", tracking.at("/order/orderStatus").asText());
        assertEquals("PAID", tracking.at("/order/paymentStatus").asText());
        assertEquals(5, tracking.path("history").size());
        String review = "{\"productId\":" + product + ",\"rating\":5,\"comment\":\"Fresh\"}";
        long reviewId = api("POST", "/reviews", user, review).get("reviewId").asLong();
        send("POST", "/reviews", user, review, 409);
        String other = customer();
        send("DELETE", "/reviews/" + reviewId, other, null, 404);
        api("PUT", "/reviews/" + reviewId, user, "{\"rating\":4}");
        assertEquals(
                4,
                api("GET", "/reviews/product/" + product, null, null).get("averageRating").asInt());
        send("DELETE", "/reviews/" + reviewId, user, null, 204);
        assertTrue(
                api("GET", "/admin/reports/sales", admin, null).get("dailySales").asInt() >= 104);
        assertTrue(api("GET", "/admin/dashboard", admin, null).get("totalRevenue").asInt() >= 104);
        String invoice = "/orders/" + id + "/invoice";
        send("GET", invoice, other, null, 404);
        for (String token : new String[] {user, admin}) {
            byte[] pdf =
                    send("GET", invoice, token, null, 200).getResponse().getContentAsByteArray();
            try (var doc = org.apache.pdfbox.Loader.loadPDF(pdf)) {
                String contents = new org.apache.pdfbox.text.PDFTextStripper().getText(doc);
                assertTrue(contents.contains(order.get("orderNumber").asText()));
                assertTrue(contents.contains("104.00"));
            }
        }
    }
}
