package com.dairyfarm;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.dairyfarm.repository.OrderRepository;
import com.dairyfarm.scheduler.PaymentExpiryScheduler;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.Set;
import java.util.concurrent.*;

class RazorpayMeTest extends ApiTestSupport {
    @Autowired OrderRepository orders;
    @Autowired PaymentExpiryScheduler expiry;

    private JsonNode reserve(String user, long product) throws Exception {
        return api("POST", "/orders/place", user,
                cart(user, product, 1).replace("CASH_ON_DELIVERY", "RAZORPAY_LINK"));
    }

    private String reference(JsonNode order) {
        return "/payments/razorpay-me/" + order.get("orderId") + "/reference";
    }

    private String review(JsonNode order) {
        return "/admin/orders/" + order.get("orderId") + "/razorpay-me/";
    }

    private String receipt(JsonNode order, String id, String utr) {
        return """
                {"amount":52.00,"orderNumber":"%s","transactionId":"%s","captured":true,"utr":%s}
                """.formatted(order.get("orderNumber").asText(), id, mapper.valueToTree(utr).toString());
    }

    @Test
    void utrNeedsIndependentAdminCheckBeforeConfirmation() throws Exception {
        String user = customer(), admin = admin();
        var order = reserve(user, product(admin, 1));
        assertEquals("https://razorpay.me/@akkinenisaisathwik", order.path("paymentLink").asText());
        assertEquals("PENDING", order.path("paymentStatus").asText());
        String path = "/orders/" + order.get("orderId");
        String ref = reference(order), verify = review(order) + "verify";
        String claim = "{\"reference\":\"ab1234567890\"}";
        String proof = receipt(order, "pay_Abc123456", "AB1234567890");
        assertEquals("PENDING_PAYMENT", order.path("orderStatus").asText());
        send("POST", verify, admin, proof, 409);
        send("POST", ref, customer(), claim, 404);
        send("POST", ref, user, "{\"reference\":\"bad!\"}", 400);
        send("POST", ref, user, "{\"reference\":\"1234567890\",\"status\":\"SUCCESS\"}", 400);
        send("POST", ref, user, "{\"reference\":\"invalid\"}", 400);
        var pending = api("POST", ref, user, claim);
        assertEquals("UNDER_VERIFICATION", pending.path("status").asText());
        assertEquals("AB1234567890", pending.path("submittedReference").asText());
        assertTrue(pending.path("transactionId").isNull());
        assertTrue(pending.path("paidAt").isNull());
        assertTrue(api("GET", path, user, null).path("expiresAt").isNull());
        expiry.releaseReservations();
        send("POST", ref, user, claim, 409);
        send("PATCH", path + "/cancel", user, null, 409);
        send("PATCH", "/admin" + path + "/status", admin, "{\"orderStatus\":\"CONFIRMED\"}", 400);
        send("PATCH", "/admin" + path + "/confirm-cod", admin, null, 400);
        send("POST", verify, user, proof, 403);
        send("POST", verify, admin, proof.replace("52.00", "52.01"), 400);
        send("POST", verify, admin, proof.replace("DF-", "other-"), 400);
        send("POST", verify, admin, proof.replace("AB123", "AC123"), 400);
        send("POST", verify, admin, proof.replace("true", "false"), 400);
        assertEquals("UNDER_VERIFICATION", api("GET", path, user, null).path("paymentStatus").asText());
        var paid = api("POST", verify, admin, proof);
        assertEquals("PAID", paid.path("status").asText());
        assertEquals("pay_Abc123456", paid.path("transactionId").asText());
        assertTrue(paid.path("paidAt").isTextual());
        assertEquals("CONFIRMED", api("GET", path, user, null).path("orderStatus").asText());
        send("POST", verify, admin, proof, 409);
        send("POST", ref, user, claim, 409);

        var tracked = api("GET", path + "/track", user, null);
        assertEquals("PAID", tracked.at("/order/paymentStatus").asText());
        assertEquals("AB1234567890", tracked.at("/order/submittedReference").asText());
        assertEquals("pay_Abc123456", tracked.at("/order/transactionId").asText());
        assertTrue(api("GET", "/notifications", user, null).toString().contains("PAID"));
        var another = reserve(user, product(admin, 1));
        send("POST", reference(another), user, claim.replace("ab", "AB"), 409);
        send("POST", reference(another), user, "{\"reference\":\"pay_abc123456\"}", 409);
        api("POST", reference(another), user, "{\"reference\":\"612345678911\"}");
        send("POST", review(another) + "verify", admin, receipt(another, "pay_Abc123456", "612345678911"), 409);
        api("PATCH", path + "/cancel", user, null);
        String refund = "{\"amount\":52,\"transactionId\":\"pay_Abc123456\",\"refundId\":\"rfnd_1234567\"}";
        send("POST", "/admin" + path + "/refund", admin, null, 400);
        send("POST", review(order) + "refund", admin, refund.replace("52", "51"), 400);
        assertEquals("REFUNDED", api("POST", review(order) + "refund", admin, refund).path("status").asText());
    }

    @Test
    void rejectionAndExpiryReleaseOnlyOnceAndNeverConfirm() throws Exception {
        String user = customer(), admin = admin();
        long product = product(admin, 1);
        var order = reserve(user, product);
        String claim = "{\"reference\":\"pay_Example123\"}";
        api("POST", reference(order), user, claim);
        send("POST", review(order) + "verify", admin, receipt(order, "pay_example123", null), 400);
        String reason = "{\"reason\":\"No matching transaction\"}";
        send("POST", review(order) + "reject", user, reason, 403);
        var result = api("POST", review(order) + "reject", admin, reason);
        assertEquals("REJECTED", result.path("status").asText());
        assertEquals("No matching transaction", result.path("rejectionReason").asText());
        send("POST", review(order) + "reject", admin, reason, 409);
        send("POST", review(order) + "verify", admin, receipt(order, "pay_Example123", null), 409);
        assertEquals(1, stock(product));
        var next = reserve(user, product);
        send("POST", reference(next), user, claim, 409);
        var entity = orders.findById(next.get("orderId").asLong()).orElseThrow();
        entity.setExpiresAt(Instant.now().minusSeconds(5));
        orders.save(entity);
        send("POST", reference(next), user, claim, 409);
        expiry.releaseReservations();
        assertEquals(1, stock(product));
    }

    @Test
    void concurrentOrdersCannotShareAReference() throws Exception {
        String user = customer();
        long product = product(admin(), 2);
        var a = reserve(user, product);
        var b = reserve(user, product);
        var pool = Executors.newFixedThreadPool(2);
        var start = new CyclicBarrier(2);
        try {
            var first = pool.submit(() -> submit(start, user, a));
            var second = pool.submit(() -> submit(start, user, b));
            int x = first.get(20, TimeUnit.SECONDS), y = second.get(20, TimeUnit.SECONDS);
            assertEquals(Set.of(200, 409), Set.of(x, y));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void swaggerDescribesTheUploadAndAdminReviewEndpoints() throws Exception {
        var docs = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/v3/api-docs"))
                .andReturn().getResponse();
        assertEquals(200, docs.getStatus());
        var api = mapper.readTree(docs.getContentAsByteArray());
        var upload = api.path("paths").path("/api/payments/razorpay-me/{id}/receipt").path("post");
        assertTrue(upload.at("/requestBody/content").has("multipart/form-data"));
        var properties = api.at("/components/schemas/RazorpayMeReceiptRequest/properties");
        assertTrue(properties.has("reference"));
        assertEquals("binary", properties.at("/screenshot/format").asText());
        assertTrue(api.path("paths").has("/api/admin/orders/{id}/razorpay-me/verify"));
    }

    @Test
    void receiptIsPrivateAndInvalidUploadsDoNotReserveAReference() throws Exception {
        String user = customer(), admin = admin();
        var order = reserve(user, product(admin, 1));
        String path = "/api" + reference(order).replace("/reference", "/receipt");
        var buffer = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(4, 4, 1), "png", buffer);
        for (byte[] bytes : new byte[][] { "bad".getBytes(), buffer.toByteArray() }) {
            boolean valid = bytes.length > 3;
            var result = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(path)
                            .file("screenshot", bytes).param("reference", "610123456789")
                            .header("Authorization", "Bearer " + user))
                    .andReturn().getResponse();
            assertEquals(valid ? 200 : 400, result.getStatus());
            if (!valid) continue;
            var payment = mapper.readTree(result.getContentAsByteArray());
            assertTrue(payment.path("hasScreenshot").asBoolean());
            assertEquals("UNDER_VERIFICATION", payment.path("status").asText());
            assertEquals("Riya Sharma", payment.path("customerName").asText());
            String image = "/admin/payments/" + payment.get("paymentId") + "/screenshot";
            send("GET", image, user, null, 403);
            send("GET", image, null, null, 401);
            var response = send("GET", image, admin, null, 200).getResponse();
            assertEquals("image/png", response.getContentType());
            assertEquals("no-store", response.getHeader("Cache-Control"));
            assertTrue(response.getContentLength() > 0);
        }
    }

    private int submit(CyclicBarrier start, String user, JsonNode order) throws Exception {
        start.await(5, TimeUnit.SECONDS);
        return mvc.perform(post("/api" + reference(order))
                        .header("Authorization", "Bearer " + user)
                        .contentType("application/json")
                        .content("{\"reference\":\"632145678901\"}"))
                .andReturn().getResponse().getStatus();
    }
}
