package com.dairyfarm.dto.request;

import jakarta.validation.constraints.*;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryRequest {
    @NotNull @Positive private Long orderId;

    @NotBlank
    @Size(max = 120)
    private String deliveryPersonName;

    @NotBlank
    @Pattern(regexp = "[6-9][0-9]{9}")
    private String deliveryPersonPhone;
}
