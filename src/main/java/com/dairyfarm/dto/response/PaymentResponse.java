package com.dairyfarm.dto.response;

import com.dairyfarm.enums.*;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PaymentResponse {
    private Long paymentId;

    private Long orderId;

    private PaymentMethod paymentMethod;

    private BigDecimal amount;

    private String currency;

    private PaymentStatus status;

    private String gatewayOrderId;

    private String transactionId;

    private String refundId;

    private Instant createdAt;

    private Instant paidAt;
}
