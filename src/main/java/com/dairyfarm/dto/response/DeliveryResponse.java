package com.dairyfarm.dto.response;

import com.dairyfarm.enums.*;

import lombok.*;

import java.time.Instant;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryResponse {
    private Long deliveryId;

    private Long orderId;

    private String deliveryPersonName;

    private String deliveryPersonPhone;

    private LocalDate deliveryDate;

    private DeliverySlot deliverySlot;

    private Instant deliveredAt;

    private DeliveryStatus deliveryStatus;
}
