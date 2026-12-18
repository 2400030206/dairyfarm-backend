package com.dairyfarm.dto.request;

import com.dairyfarm.enums.*;

import jakarta.validation.constraints.*;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderStatusRequest {
    @NotNull private OrderStatus orderStatus;
}
