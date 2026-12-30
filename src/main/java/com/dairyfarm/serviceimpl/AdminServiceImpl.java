package com.dairyfarm.serviceimpl;

import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.enums.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.repository.*;
import com.dairyfarm.service.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
@Transactional(readOnly = true)
@PreAuthorize("hasRole('ADMIN')")
public class AdminServiceImpl implements AdminService {
    private static final List<PaymentStatus> COLLECTED = List.of(PaymentStatus.PAID, PaymentStatus.SUCCESS);

    @Autowired private UserRepository users;

    @Autowired private ProductRepository products;

    @Autowired private OrderRepository orders;

    @Autowired private SubscriptionRepository subscriptions;

    @Autowired private PaymentRepository transactions;

    @Autowired private OrderService orderService;

    @Autowired private PaymentService paymentService;

    @Autowired private ProductService productService;

    @Autowired private SubscriptionService subscriptionService;

    @Autowired private Clock clock;

    @Override
    public DashboardResponse getDashboardStatistics() {
        return new DashboardResponse(
                users.countByRole(Role.ROLE_USER),
                products.count(),
                orders.count(),
                subscriptions.countBySubscriptionStatus(SubscriptionStatus.ACTIVE),
                getLowStockProducts().size(),
                getExpiredProducts().size(),
                getTotalRevenue());
    }

    @Override
    public Page<UserResponse> getAllUsers(int page, int size) {
        return users.findByRole(Role.ROLE_USER, Pages.of(page, size, "userId"))
                .map(
                        u ->
                                new UserResponse(
                                        u.getUserId(),
                                        u.getFullName(),
                                        u.getEmail(),
                                        u.getMobileNumber(),
                                        u.getRole()));
    }

    @Override
    public Page<OrderResponse> getAllOrders(int page, int size) {
        return orderService.getAllOrders(page, size);
    }

    @Override
    public Page<PaymentResponse> getAllPayments(int page, int size) {
        return paymentService.getAllPayments(page, size);
    }

    @Override
    public Page<SubscriptionResponse> getAllSubscriptions(int page, int size) {
        return subscriptionService.getAllSubscriptions(page, size);
    }

    @Override
    public List<ProductResponse> getLowStockProducts() {
        return productService.getLowStockProducts();
    }

    @Override
    public List<BatchResponse> getExpiredProducts() {
        return productService.getExpiredProducts();
    }

    @Override
    public BigDecimal getTotalRevenue() {
        return transactions.total(COLLECTED);
    }

    @Override
    public BigDecimal getDailySales(LocalDate day) {
        return revenue(day, day);
    }

    @Override
    public BigDecimal getWeeklySales(LocalDate day) {
        return revenue(day.minusDays(day.getDayOfWeek().getValue() - 1L), day);
    }

    @Override
    public BigDecimal getMonthlySales(LocalDate day) {
        return revenue(day.withDayOfMonth(1), day);
    }

    private BigDecimal revenue(LocalDate first, LocalDate last) {
        return transactions.revenue(
                COLLECTED,
                first.atStartOfDay(clock.getZone()).toInstant(),
                last.plusDays(1).atStartOfDay(clock.getZone()).toInstant());
    }

    @Override
    public SalesResponse salesReport(LocalDate date) {
        if (date == null) date = LocalDate.now(clock);
        if (date.isBefore(LocalDate.of(1970, 1, 1)) || date.isAfter(LocalDate.now(clock)))
            throw new ApiException("Choose a historical or current date");
        return new SalesResponse(
                date,
                getDailySales(date),
                getWeeklySales(date),
                getMonthlySales(date),
                getTotalRevenue());
    }
}
