package com.dairyfarm.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutResponse {
    private Long orderId;

    private String keyId;

    private String razorpayOrderId;

    private long amountPaise;

    private String currency;
}
