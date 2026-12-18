package com.dairyfarm.dto.request;

import jakarta.validation.constraints.*;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class VerifyPaymentRequest {
    @NotNull @Positive private Long orderId;

    @NotBlank
    @Pattern(regexp = "order_[A-Za-z0-9]{1,80}")
    private String razorpayOrderId;

    @NotBlank
    @Pattern(regexp = "pay_[A-Za-z0-9]{1,80}")
    private String razorpayPaymentId;

    @NotBlank
    @Pattern(regexp = "[a-fA-F0-9]{64}")
    private String razorpaySignature;
}
