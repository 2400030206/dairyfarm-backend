package com.dairyfarm.config;

import com.dairyfarm.exception.ApiException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.core.env.Environment;
import org.springframework.beans.factory.annotation.Autowired;

@Component
public class RazorpayConfig {
    @Value("${app.razorpay.key-id}")
    private String keyId;

    @Value("${app.razorpay.key-secret}")
    private String keySecret;

    @Value("${app.razorpay.webhook-secret}")
    private String webhookSecret;

    @Autowired private Environment environment;

    public boolean enabled() {
        if (keySecret.isBlank()) return false;
        if (keyId.matches("rzp_live_[A-Za-z0-9]+")) return !webhookSecret.isBlank();
        return !environment.matchesProfiles("prod") && keyId.matches("rzp_test_[A-Za-z0-9]+");
    }

    public void requireEnabled() {
        if (!enabled()) throw new ApiException(503, "Online payment is unavailable. Choose cash on delivery.");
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
