package com.dairyfarm.dto.response;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TrackingResponse {
    private OrderResponse order;

    private List<HistoryResponse> history;

    private DeliveryResponse delivery;
}
