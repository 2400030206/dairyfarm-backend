package com.dairyfarm.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.*;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RegisterRequest {
    @NotBlank
    @Size(max = 100)
    @Schema(example = "Riya Sharma")
    private String fullName;

    @NotBlank
    @Pattern(regexp = "[6-9][0-9]{9}")
    @Schema(example = "9876543210")
    private String mobileNumber;

    @Email
    @NotBlank
    @Size(max = 200)
    @Schema(example = "riya@example.com")
    private String email;

    @NotBlank
    @Size(min = 8, max = 72)
    @Schema(example = "DairyExample123!")
    private String password;

    @NotBlank
    @Schema(example = "DairyExample123!")
    private String confirmPassword;
}
