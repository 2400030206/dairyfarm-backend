package com.dairyfarm.dto.request;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class VerifyResetLinkRequest {
    @NotBlank @Size(max = 1024)
    private String token;
}
