package com.dairyfarm.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.*;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AddressRequest {
    @NotBlank
    @Size(max = 120)
    @Schema(example = "Riya Sharma")
    private String fullName;

    @NotBlank
    @Pattern(regexp = "[6-9][0-9]{9}")
    @Schema(example = "9876543210")
    private String phoneNumber;

    @NotBlank
    @Size(max = 120)
    @Schema(example = "5")
    private String houseNumber;

    @NotBlank
    @Size(max = 120)
    @Schema(example = "Park Road")
    private String street;

    @NotBlank
    @Size(max = 120)
    @Schema(example = "Pune")
    private String city;

    @NotBlank
    @Size(max = 120)
    @Schema(example = "Maharashtra")
    private String state;

    @NotBlank
    @Pattern(regexp = "[1-9][0-9]{5}")
    @Schema(example = "411001")
    private String pincode;

    @Size(max = 120)
    @Schema(example = "Near garden")
    private String landmark;

    private boolean defaultAddress;
}
