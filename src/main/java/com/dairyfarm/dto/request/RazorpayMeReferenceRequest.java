package com.dairyfarm.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.*;

@Getter
@Setter
public class RazorpayMeReferenceRequest {
    @NotBlank
    @Size(max = 84)
    @Pattern(regexp = "pay_[A-Za-z0-9]{6,80}|(?=[A-Za-z0-9]*[0-9])[A-Za-z0-9]{6,35}",
            message = "must be a Razorpay payment ID or alphanumeric bank reference")
    @Schema(example = "612345678901", description = "Payment ID (pay_...) or UTR from the receipt")
    private String reference;
}
