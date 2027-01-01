package com.dairyfarm;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.dairyfarm.repository.OrderRepository;
import com.dairyfarm.scheduler.PaymentExpiryScheduler;
import com.dairyfarm.serviceimpl.RazorpayGateway;
import com.fasterxml.jackson.databind.JsonNode;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

@TestPropertySource(
        properties = {
            "app.razorpay.key-id=rzp_test_mock",
            "app.razorpay.key-secret=checkout-test",
            "app.razorpay.webhook-secret=event-test"
        })
class PaymentTest extends ApiTestSupport {
    @MockitoBean RazorpayGateway gateway;
    @Autowired OrderRepository orders;
    @Autowired PaymentExpiryScheduler expiry;
    @Autowired org.springframework.jdbc.core.JdbcTemplate db;

    private String hmac(String text, String key) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
    }

    private JsonNode checkout(String user, String admin, String suffix) throws Exception {
        String body = cart(user, product(admin, 1), 1).replace("CASH_ON_DELIVERY", "RAZORPAY");
        var order = api("POST", "/orders/place", user, body);
        String number = order.get("orderNumber").asText();
        when(gateway.create(number, 5200))
                .thenReturn(
                        mapper.readTree(
                                """
                                {"id":"order_%s","amount":5200,"receipt":"%s","currency":"INR"}
                                """
                                        .formatted(suffix, number)));
        String request = "{\"orderId\":" + order.get("orderId") + "}";
        when(gateway.attempts("order_" + suffix)).thenReturn(mapper.createArrayNode());
        for (int i = 0; i < 2; i++) api("POST", "/payments/create-order", user, request);
        verify(gateway, times(1)).create(number, 5200);
        return order;
    }

    @Test
    void retiredManualFlowIsReadOnlyAndSwaggerDescribesCheckout() throws Exception {
        String user = customer();
        String body = cart(user, product(admin(), 1), 1);
        for (String retired : new String[]{"RAZORPAY_ME", "RAZORPAY_LINK"})
            send("POST", "/orders/place", user, body.replace("CASH_ON_DELIVERY", retired), 400);
        var docs = mapper.readTree(mvc.perform(get("/v3/api-docs")).andReturn()
                .getResponse().getContentAsByteArray()).path("paths");
        for (String path : new String[]{"payments/create-order", "payments/verify", "payments/webhook",
                "payments/status/{orderId}", "orders/cod"}) assertTrue(docs.has("/api/" + path));
        assertFalse(docs.has("/api/payments/razorpay-me/{id}/reference"));
        assertFalse(docs.has("/api/admin/orders/{id}/razorpay-me/verify"));
        verifyNoInteractions(gateway);
    }

    @Test
    void validatesSignatureAmountAndDuplicateCallbacks() throws Exception {
        String user = customer();
        var order = checkout(user, admin(), "first");
        String body =
                """
{"orderId":%s,"razorpayOrderId":"order_first","razorpayPaymentId":"pay_first","razorpaySignature":"%s"}
"""
                        .formatted(
                                order.get("orderId"),
                                hmac("order_first|pay_first", "checkout-test"));
        send("POST", "/payments/verify", user, body.replace("pay_first", "pay_second"), 401);
        send("POST", "/payments/verify", customer(), body, 404);
        var captured =
                """
{"id":"pay_first","order_id":"order_first","amount":5200,"currency":"INR","captured":true,"status":"captured","amount_refunded":0}
""";
        when(gateway.payment("pay_first"))
                .thenReturn(
                        mapper.readTree(captured.replace("5200", "100")),
                        mapper.readTree(captured.replace("INR", "USD")),
                        mapper.readTree(captured.replace("order_first", "order_another")),
                        mapper.readTree(captured.replace("amount_refunded\":0", "amount_refunded\":10")),
                        mapper.readTree(captured));
        for (int i = 0; i < 3; i++) send("POST", "/payments/verify", user, body, 400);
        send("POST", "/payments/verify", user, body, 409);
        for (int i = 0; i < 2; i++)
            assertEquals(
                    "PAID", api("POST", "/payments/verify", user, body).get("status").asText());
        verify(gateway, times(5)).payment("pay_first");
        assertEquals(
                "CONFIRMED",
                api("GET", "/orders/" + order.get("orderId"), user, null)
                        .get("orderStatus")
                        .asText());
    }

    @Test
    void retryChecksGatewayAndRefreshRecoversCaptureWithoutBrowserCallback() throws Exception {
        String user = customer(), other = customer();
        var order = checkout(user, admin(), "recover");
        long id = order.get("orderId").asLong();
        String path = "/payments/status/" + id;
        send("GET", path, other, null, 404);
        send("GET", path, null, null, 401);
        String request = "{\"orderId\":" + id + "}";
        send("POST", "/payments/create-order", other, request, 404);
        String attempt = """
                {"id":"pay_recover","order_id":"order_recover","method":"upi","amount":5200,
                 "currency":"INR","captured":true,"amount_refunded":0,"status":"captured"}
                """;
        var failed = mapper.readTree(attempt.replace("pay_recover", "pay_fail").replace(":true", ":false")
                .replace("\"captured\"}", "\"failed\"}"));
        var pending = mapper.readTree(attempt.replace(":true", ":false").replace("\"captured\"}", "\"authorized\"}"));
        when(gateway.attempts("order_recover")).thenReturn(mapper.createArrayNode().add(failed));
        var declined = api("GET", path, user, null);
        assertEquals("FAILED", declined.path("status").asText());
        assertTrue(declined.path("retryAllowed").asBoolean());
        assertEquals("order_recover", api("POST", "/payments/create-order", user, request).path("razorpayOrderId").asText());
        when(gateway.attempts("order_recover")).thenReturn(mapper.createArrayNode().add(pending).add(failed));
        send("POST", "/payments/create-order", user, request, 409);
        var waiting = api("GET", path, user, null);
        assertEquals("PROCESSING", waiting.path("status").asText());
        assertFalse(waiting.path("retryAllowed").asBoolean());
        when(gateway.attempts("order_recover")).thenReturn(mapper.createArrayNode().add(failed).add(mapper.readTree(attempt)));
        for (int i = 0; i < 2; i++) {
            var paid = api("GET", path, user, null);
            assertEquals("PAID", paid.path("status").asText());
            assertEquals("UPI", paid.path("instrument").asText());
            assertEquals("CONFIRMED", paid.path("orderStatus").asText());
            assertFalse(paid.path("retryAllowed").asBoolean());
        }
        send("POST", "/payments/create-order", user, request, 409);
        assertEquals(0, stock(order.at("/items/0/productId").asLong()));
        assertEquals(3, api("GET", "/orders/" + id + "/track", user, null).path("history").size());
        verify(gateway, times(1)).create(anyString(), anyLong());
    }

    @Test
    void webhookConfirmsOnceAndIgnoresAnOlderFailure() throws Exception {
        String user = customer();
        var order = checkout(user, admin(), "hook");
        long id = order.get("orderId").asLong();
        var remote = mapper.readTree("""
                {"id":"pay_hook","order_id":"order_hook","amount":5200,"currency":"INR",
                 "status":"captured","captured":true,"amount_refunded":0}
                """);
        when(gateway.payment("pay_hook")).thenReturn(remote);
        String event = "{ \"event\": \"order.paid\", \"payload\":{\"payment\":{\"entity\":" + remote + "}}}\n";
        for (String json : new String[]{event, event,
                event.replace("order.paid", "payment.failed").replace("pay_hook", "pay_old")}) {
            assertEquals(204, mvc.perform(post("/api/payments/webhook")
                    .contentType("application/json").content(json)
                    .header("X-Razorpay-Signature", hmac(json, "event-test")))
                    .andReturn().getResponse().getStatus());
        }
        assertEquals("PAID", api("GET", "/payments/status/" + id, user, null).path("status").asText());
        assertEquals(0, stock(order.at("/items/0/productId").asLong()));
        assertEquals(1, db.queryForObject("select count(*) from invoices where order_id=?", Integer.class, id));
        assertEquals(1, db.queryForObject("select count(*) from notifications n join users u on u.user_id=n.user_id"
                + " where u.role='ROLE_ADMIN' and n.message like ?", Integer.class,
                "%" + order.path("orderNumber").asText() + "%"));
        verify(gateway).payment("pay_hook");
        verify(gateway, never()).payment("pay_old");
    }

    @Test
    void quoteAndGatewayUseDatabaseDeliveryFeeAndPaise() throws Exception {
        String user = customer();
        String body = cart(user, product(admin(), 1), 1).replace("CASH_ON_DELIVERY", "RAZORPAY");
        db.update("insert into delivery_rates(id,charge) values (1,2.25)");
        try {
            var quote = api("POST", "/orders/preview", user, body);
            assertEquals(54.25, quote.get("totalAmount").asDouble());
            send("POST", "/orders/place", user, body.replace("}", ",\"expectedTotal\":52}"), 409);
            var order = api("POST", "/orders/place", user, body);
            String number = order.get("orderNumber").asText();
            when(gateway.create(number, 5425)).thenReturn(mapper.readTree("""
                    {"id":"order_fee","amount":5425,"receipt":"%s","currency":"INR"}
                    """.formatted(number)));
            var result = api("POST", "/payments/create-order", user, "{\"orderId\":" + order.get("orderId") + "}");
            assertEquals(5425, result.path("amountPaise").asInt());
            assertFalse(result.toString().contains("checkout-test"));
            assertFalse(result.toString().contains("event-test"));
        } finally {
            db.update("delete from delivery_rates where id=1");
        }
    }

    @Test
    void cancelledOrderCannotBePaidOrReleaseTwice() throws Exception {
        String user = customer();
        var order = checkout(user, admin(), "cancel");
        long id = order.path("orderId").asLong();
        api("PATCH", "/orders/" + id + "/cancel", user, null);
        assertFalse(api("GET", "/payments/status/" + id, user, null).path("retryAllowed").asBoolean());
        send("POST", "/payments/create-order", user, "{\"orderId\":" + id + "}", 409);
        assertEquals(1, stock(order.at("/items/0/productId").asLong()));
    }

    @Test
    void lateWebhookQueuesRefundWithoutReselling() throws Exception {
        String user = customer(), admin = admin();
        var order = checkout(user, admin, "late");
        long id = order.get("orderId").asLong(), product = order.at("/items/0/productId").asLong();
        var entity = orders.findById(id).orElseThrow();
        entity.setExpiresAt(Instant.now().minusSeconds(5));
        orders.save(entity);
        expiry.releaseReservations();
        expiry.releaseReservations();
        assertEquals(1, stock(product));
        String payload =
                """
{"id":"pay_late","order_id":"order_late","amount":5200,"currency":"INR","captured":true,"status":"captured","amount_refunded":0}
""";
        when(gateway.payment("pay_late")).thenReturn(mapper.readTree(payload));
        String event =
                "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":"
                        + payload
                        + "}}}";
        for (String secret : new String[] {"wrong", "event-test", "event-test"}) {
            var response =
                    mvc.perform(
                                    post("/api/payments/webhook")
                                            .contentType("application/json")
                                            .content(event)
                                            .header("X-Razorpay-Signature", hmac(event, secret)))
                            .andReturn()
                            .getResponse();
            assertEquals(secret.equals("wrong") ? 401 : 204, response.getStatus());
        }
        var result = api("GET", "/orders/" + id, user, null);
        assertEquals("CANCELLED", result.get("orderStatus").asText());
        assertEquals("REFUND_PENDING", result.get("paymentStatus").asText());
        when(gateway.refund(eq("pay_late"), eq(5200L), anyString()))
                .thenReturn(
                        mapper.readTree(
                                """
{"payment_id":"pay_late","id":"rfnd_test","amount":5200,"currency":"INR","status":"processed"}
"""));
        for (int i = 0; i < 2; i++)
            assertEquals(
                    "REFUNDED",
                    api("POST", "/admin/orders/" + id + "/refund", admin, null)
                            .get("status")
                            .asText());
        verify(gateway, times(1)).refund(eq("pay_late"), eq(5200L), anyString());
        assertEquals(1, stock(product));
    }
}
