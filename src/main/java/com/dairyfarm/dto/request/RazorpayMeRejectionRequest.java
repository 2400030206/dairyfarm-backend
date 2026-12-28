package com.dairyfarm.dto.request;

import jakarta.validation.constraints.*;
import lombok.*;

@Getter
@Setter
public class RazorpayMeRejectionRequest {
    @NotBlank @Size(max = 250)
    private String reason;
}
