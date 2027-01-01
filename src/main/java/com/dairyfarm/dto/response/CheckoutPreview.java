package com.dairyfarm.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record CheckoutPreview(
        List<OrderItemResponse> items, BigDecimal discount, BigDecimal deliveryCharge, BigDecimal totalAmount) {}
