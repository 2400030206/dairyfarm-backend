package com.dairyfarm.serviceimpl;

import com.dairyfarm.config.RazorpayConfig;
import com.dairyfarm.exception.ApiException;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import org.json.JSONObject;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Map;

// Only this class communicates with the payment provider.
@Component
public class RazorpayGateway {
    @Autowired private RazorpayConfig config;
    @Autowired private ObjectMapper mapper;
    private final RestClient client;

    public RazorpayGateway() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        client =
                RestClient.builder()
                        .baseUrl("https://api.razorpay.com/v1")
                        .requestFactory(factory)
                        .build();
    }

    public JsonNode create(String receipt, long paise) {
        config.requireEnabled();
        try {
            var sdk = new RazorpayClient(config.keyId(), config.keySecret(), false);
            JSONObject request = new JSONObject()
                    .put("amount", paise).put("currency", "INR").put("receipt", receipt);
            return mapper.readTree(sdk.orders.create(request).toJson().toString());
        } catch (RazorpayException | java.io.IOException | RuntimeException ex) {
            throw new ApiException(502, "Unable to create a Razorpay order. Check your order status.");
        }
    }

    public JsonNode attempts(String gatewayId) {
        JsonNode result = execute(client.get().uri("/orders/{id}/payments", gatewayId));
        JsonNode items = result.path("items");
        if (!items.isArray() || result.path("count").asInt(-1) != items.size())
            throw new ApiException(502, "Unable to check payment attempts");
        return items;
    }

    public JsonNode payment(String id) {
        return execute(client.get().uri("/payments/{id}", id));
    }

    public JsonNode refund(String transactionId, long amount, String receipt) {
        return execute(
                client.post()
                        .uri("/payments/{id}/refund", transactionId)
                        .header("X-Refund-Idempotency", receipt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of("amount", amount, "speed", "normal", "receipt", receipt)));
    }

    public JsonNode fetchRefund(String id) {
        return execute(client.get().uri("/refunds/{id}", id));
    }

    private JsonNode execute(RestClient.RequestHeadersSpec<?> request) {
        try {
            JsonNode result =
                    request.headers(
                                    headers ->
                                            headers.setBasicAuth(
                                                    config.keyId(), config.keySecret()))
                            .retrieve()
                            .body(JsonNode.class);
            if (result == null) throw new ApiException(502, "Empty Razorpay response");
            return result;
        } catch (RestClientException ex) {
            throw new ApiException(
                    502, "Razorpay request failed. Check credentials and gateway status.");
        }
    }
}
