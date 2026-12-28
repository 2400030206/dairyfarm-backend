package com.dairyfarm.enums;

public enum PaymentMethod {
    UPI,
    CREDIT_CARD,
    DEBIT_CARD,
    CASH_ON_DELIVERY,
    NET_BANKING,
    RAZORPAY_ME;

    public boolean usesCheckout() {
        return this != CASH_ON_DELIVERY && this != RAZORPAY_ME;
    }
}
