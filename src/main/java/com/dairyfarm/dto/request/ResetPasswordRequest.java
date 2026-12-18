package com.dairyfarm.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResetPasswordRequest {
    @NotBlank @Email @Size(max = 200)
    private String email;

    @Schema(description = "The token from the emailed reset link", accessMode = Schema.AccessMode.WRITE_ONLY)
    @NotBlank @Size(max = 1024)
    private String token;

    @Schema(description = "At least 12 characters including uppercase, lowercase and a number. Maximum 72 UTF-8 bytes.")
    @NotBlank @Size(min = 12, max = 72)
    @Pattern(regexp = "(?s)(?=.*[A-Z])(?=.*[a-z])(?=.*[0-9]).*",
            message = "must include an uppercase letter, a lowercase letter and a number")
    private String newPassword;

    @NotBlank @Size(max = 72)
    private String confirmPassword;
}
