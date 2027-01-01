package com.dairyfarm.enums;

public enum PaymentStatus {
    PENDING,
    PROCESSING,
    COD_PENDING,
    UNDER_VERIFICATION,
    PAID,
    REJECTED,
    FAILED,
    REFUND_PENDING,
    REFUNDED,
    // Keep existing transactions readable without rewriting them.
    PENDING_VERIFICATION,
    SUCCESS;

    public PaymentStatus canonical() {
        return switch (this) {
            case PENDING_VERIFICATION -> UNDER_VERIFICATION;
            case SUCCESS -> PAID;
            default -> this;
        };
    }
}
