package com.dairyfarm.enums;

public enum PaymentMethod {
    RAZORPAY,
    UPI,
    CREDIT_CARD,
    DEBIT_CARD,
    CASH_ON_DELIVERY,
    NET_BANKING,
    RAZORPAY_LINK,
    RAZORPAY_ME; // Existing rows and older clients.

    public PaymentMethod canonical() {
        return this == RAZORPAY_ME ? RAZORPAY_LINK : this;
    }

    public boolean usesCheckout() {
        return this != CASH_ON_DELIVERY && canonical() != RAZORPAY_LINK;
    }
}
