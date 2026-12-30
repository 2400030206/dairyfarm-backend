package com.dairyfarm.service;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.Order;

import java.math.BigDecimal;
import java.util.List;

public interface CouponService {
    CouponResponse createCoupon(CouponRequest request);

    List<CouponResponse> getCoupons();

    BigDecimal preview(String code, BigDecimal total);

    BigDecimal redeem(String code, Order order);
}
