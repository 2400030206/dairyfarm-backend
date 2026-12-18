package com.dairyfarm.dto.request;

import com.dairyfarm.enums.*;

import jakarta.validation.constraints.*;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryStatusRequest {
    @NotNull private DeliveryStatus deliveryStatus;
}
