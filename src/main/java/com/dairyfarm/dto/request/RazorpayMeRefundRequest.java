package com.dairyfarm.dto.request;

import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
public class RazorpayMeRefundRequest {
    @NotNull @Positive @Digits(integer = 9, fraction = 2)
    private BigDecimal amount;

    @NotBlank @Pattern(regexp = "pay_[A-Za-z0-9]{6,80}")
    private String transactionId;

    @NotBlank @Pattern(regexp = "rfnd_[A-Za-z0-9]{6,80}")
    private String refundId;
}
