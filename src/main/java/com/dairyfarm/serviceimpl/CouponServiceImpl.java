package com.dairyfarm.serviceimpl;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.entity.Order;
import com.dairyfarm.enums.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.repository.*;
import com.dairyfarm.service.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@Transactional
public class CouponServiceImpl implements CouponService {
    @Autowired private CouponRepository coupons;

    @Autowired private CouponRedemptionRepository redemptions;

    @Autowired private Clock clock;

    @Override
    public CouponResponse createCoupon(CouponRequest request) {
        if (request.getExpiryDate().isBefore(LocalDate.now(clock)))
            throw new ApiException("Coupon already expired");
        if (request.getDiscountType() == DiscountType.PERCENTAGE
                && request.getDiscountValue().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new ApiException("Percentage cannot exceed 100");
        }
        return response(
                coupons.save(
                        new Coupon(
                                null,
                                request.getCode().toUpperCase(Locale.ROOT),
                                request.getDiscountType(),
                                request.getDiscountValue(),
                                request.getMinimumOrderAmount(),
                                request.getExpiryDate(),
                                request.getUsageLimit())));
    }

    @Override
    public List<CouponResponse> getCoupons() {
        List<CouponResponse> result = new ArrayList<>();
        for (Coupon c : coupons.findAll()) result.add(response(c));
        return result;
    }

    private CouponResponse response(Coupon c) {
        return new CouponResponse(
                c.getCouponId(),
                c.getCode(),
                c.getDiscountType(),
                c.getDiscountValue(),
                c.getMinimumOrderAmount(),
                c.getExpiryDate(),
                c.getUsageLimit(),
                redemptions.countByCoupon(c));
    }

    @Override
    public BigDecimal redeem(String code, Order order) {
        if (code == null || code.isBlank()) return BigDecimal.ZERO;
        Coupon coupon = find(code);
        BigDecimal discount = calculate(coupon, order.getTotalAmount());
        redemptions.save(new CouponRedemption(null, order, coupon, discount));
        return discount;
    }

    @Override
    public BigDecimal preview(String code, BigDecimal total) {
        if (code == null || code.isBlank()) return BigDecimal.ZERO;
        return calculate(find(code), total);
    }

    private Coupon find(String code) {
        return coupons.findByCode(code.trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new ApiException("Unknown coupon"));
    }

    private BigDecimal calculate(Coupon coupon, BigDecimal total) {
        if (coupon.getExpiryDate().isBefore(LocalDate.now(clock))
                || total.compareTo(coupon.getMinimumOrderAmount()) < 0
                || redemptions.countByCoupon(coupon) >= coupon.getUsageLimit())
            throw new ApiException("Coupon expired, exhausted or below minimum");
        BigDecimal discount = coupon.getDiscountValue();
        if (coupon.getDiscountType() == DiscountType.PERCENTAGE) {
            discount = total.multiply(discount).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
        }
        return discount.min(total);
    }
}
