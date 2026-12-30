package com.dairyfarm;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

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

    private String hmac(String text, String key) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
    }

    private JsonNode checkout(String user, String admin, String suffix) throws Exception {
        String body = cart(user, product(admin, 1), 1).replace("CASH_ON_DELIVERY", "UPI");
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
        for (int i = 0; i < 2; i++) api("POST", "/payments/create", user, request);
        verify(gateway, times(1)).create(number, 5200);
        return order;
    }

    @Test
    void manualPaymentsCannotUseCheckoutAndViceVersa() throws Exception {
        String user = customer(), admin = admin();
        var checkout = checkout(user, admin, "separate");
        send("POST", "/payments/razorpay-me/" + checkout.get("orderId") + "/reference",
                user, "{\"reference\":\"pay_Example123\"}", 409);
        var manual = api("POST", "/orders/place", user,
                cart(user, product(admin, 1), 1).replace("CASH_ON_DELIVERY", "RAZORPAY_ME"));
        send("POST", "/payments/create", user, "{\"orderId\":" + manual.get("orderId") + "}", 400);
        verify(gateway, times(1)).create(anyString(), anyLong());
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
        var captured =
                """
{"id":"pay_first","order_id":"order_first","amount":5200,"currency":"INR","captured":true,"status":"captured","amount_refunded":0}
""";
        when(gateway.payment("pay_first"))
                .thenReturn(
                        mapper.readTree(captured.replace("5200", "100")),
                        mapper.readTree(captured.replace("amount_refunded\":0", "amount_refunded\":10")),
                        mapper.readTree(captured));
        send("POST", "/payments/verify", user, body, 400);
        send("POST", "/payments/verify", user, body, 409);
        for (int i = 0; i < 2; i++)
            assertEquals(
                    "PAID", api("POST", "/payments/verify", user, body).get("status").asText());
        verify(gateway, times(3)).payment("pay_first");
        assertEquals(
                "PLACED",
                api("GET", "/orders/" + order.get("orderId"), user, null)
                        .get("orderStatus")
                        .asText());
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
