package com.dairyfarm.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.*;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProfileRequest {
    @NotBlank
    @Size(max = 100)
    @Schema(example = "Riya Sharma")
    private String fullName;

    @NotBlank
    @Pattern(regexp = "[6-9][0-9]{9}")
    @Schema(example = "9876543210")
    private String mobileNumber;
}
