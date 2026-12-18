package com.dairyfarm.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RecoveryKeyRequest {
    @NotBlank @Size(max = 72)
    private String currentPassword;
}
