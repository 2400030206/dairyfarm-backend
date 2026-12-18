package com.dairyfarm.service;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;

import org.springframework.data.domain.Page;

public interface DeliveryService {
    DeliveryResponse assignDelivery(DeliveryRequest request);

    DeliveryResponse updateDeliveryStatus(Long id, DeliveryStatusRequest request);

    Page<DeliveryResponse> getDeliveries(int page, int size);
}
