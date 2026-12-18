package com.dairyfarm.config;

import com.dairyfarm.exception.ApiException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class RazorpayConfig {
    @Value("${app.razorpay.key-id}")
    private String keyId;

    @Value("${app.razorpay.key-secret}")
    private String keySecret;

    @Value("${app.razorpay.webhook-secret}")
    private String webhookSecret;

    public void requireEnabled() {
        if (!keyId.startsWith("rzp_test_") || keySecret.isBlank()) {
            throw new ApiException(
                    503,
                    "Online payments require Razorpay test credentials. Use cash on delivery.");
        }
    }

    public String keyId() {
        requireEnabled();
        return keyId;
    }

    public String keySecret() {
        requireEnabled();
        return keySecret;
    }

    public String webhookSecret() {
        requireEnabled();
        if (webhookSecret.isBlank())
            throw new ApiException(503, "Razorpay webhook secret is missing");
        return webhookSecret;
    }
}
