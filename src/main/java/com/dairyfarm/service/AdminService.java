package com.dairyfarm.service;

import com.dairyfarm.dto.response.*;

import org.springframework.data.domain.Page;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface AdminService {
    DashboardResponse getDashboardStatistics();

    Page<UserResponse> getAllUsers(int page, int size);

    Page<OrderResponse> getAllOrders(int page, int size);

    Page<PaymentResponse> getAllPayments(int page, int size);

    Page<SubscriptionResponse> getAllSubscriptions(int page, int size);

    List<ProductResponse> getLowStockProducts();

    List<BatchResponse> getExpiredProducts();

    BigDecimal getTotalRevenue();

    BigDecimal getDailySales(LocalDate day);

    BigDecimal getWeeklySales(LocalDate day);

    BigDecimal getMonthlySales(LocalDate day);

    SalesResponse salesReport(LocalDate date);
}
