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

    @Value("${app.razorpay.payment-link}")
    private String paymentLink;

    @Autowired private Environment environment;

    public String paymentLink() {
        if (!paymentLink.matches("https://razorpay[.]me/@[A-Za-z0-9_.-]+"))
            throw new ApiException(503, "The payment link is unavailable. Please contact the store.");
        return paymentLink;
    }

    public boolean live() {
        return keyId.startsWith("rzp_live_") && !keySecret.isBlank();
    }

    public void requireEnabled() {
        boolean localTest = !environment.matchesProfiles("prod")
                && keyId.startsWith("rzp_test_") && !keySecret.isBlank();
        if (!localTest && (!live() || webhookSecret.isBlank())) {
            throw new ApiException(
                    503,
                    "Integrated Checkout is disabled. Use Razorpay.me or cash on delivery.");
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
