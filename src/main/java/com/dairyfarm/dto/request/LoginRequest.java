package com.dairyfarm.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.*;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LoginRequest {
    @Email
    @NotBlank
    @Size(max = 200)
    @Schema(example = "riya@example.com")
    private String email;

    @NotBlank
    @Size(max = 72)
    @Schema(example = "DairyExample123!")
    private String password;
}
