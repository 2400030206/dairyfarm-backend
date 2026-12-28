package com.dairyfarm.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@Schema(description = "Enter values independently from the same captured INR payment in the live Razorpay dashboard.")
public class RazorpayMeVerificationRequest {
    @NotNull @Positive @Digits(integer = 9, fraction = 2)
    @Schema(example = "52.00")
    private BigDecimal amount;

    @NotBlank @Size(max = 100)
    @Schema(description = "Exact DairyConnect order number copied from the payment note")
    private String orderNumber;

    @NotBlank @Pattern(regexp = "pay_[A-Za-z0-9]{6,80}")
    @Schema(example = "pay_AbCdEf12345678")
    private String transactionId;

    @Pattern(regexp = "[A-Za-z0-9]{6,35}")
    @Schema(description = "Required when the customer submitted a bank reference", example = "612345678901")
    private String utr;

    @NotNull @AssertTrue
    @Schema(description = "Admin checked a captured INR payment with no refund", example = "true")
    private Boolean captured;
}
