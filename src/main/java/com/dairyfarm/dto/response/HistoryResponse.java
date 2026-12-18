package com.dairyfarm.dto.response;

import com.dairyfarm.enums.*;

import lombok.*;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class HistoryResponse {
    private OrderStatus orderStatus;

    private Instant changedAt;
}
