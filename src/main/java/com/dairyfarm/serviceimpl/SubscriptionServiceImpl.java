package com.dairyfarm.serviceimpl;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.enums.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.exception.ResourceNotFoundException;
import com.dairyfarm.repository.*;
import com.dairyfarm.security.CurrentUser;
import com.dairyfarm.service.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

@Service
@Transactional
public class SubscriptionServiceImpl implements SubscriptionService {
    @Autowired private SubscriptionRepository subscriptions;

    @Autowired private OrderRepository orders;

    @Autowired private OrderService orderService;

    @Autowired private AddressService addresses;

    @Autowired private NotificationService notifications;

    @Autowired private CurrentUser current;

    @Autowired private Inventory inventory;

    @Autowired private Clock clock;

    @Override
    public SubscriptionResponse createSubscription(SubscriptionRequest request) {
        LocalDate today = LocalDate.now(clock);
        if (request.getStartDate().isBefore(today)
                || request.getEndDate().isBefore(request.getStartDate())
                || request.getEndDate().isAfter(today.plusYears(10))) {
            throw new ApiException("Check dates within the next ten years");
        }
        Subscription s = new Subscription();
        s.setUser(current.lock());
        s.setDeliveryAddress(addresses.snapshot(request.getAddressId()));
        Product product = inventory.lock(request.getProductId());
        if (!product.getCategory().getCategoryName().equalsIgnoreCase("Milk"))
            throw new ApiException("Select a milk product");
        inventory.check(product, request.getQuantity(), today);
        s.setProduct(product);
        s.setQuantity(request.getQuantity());
        s.setSubscriptionType(request.getSubscriptionType());
        s.setDeliverySlot(request.getDeliverySlot());
        s.setStartDate(request.getStartDate());
        s.setEndDate(request.getEndDate());
        s.setSkips(new HashSet<>());
        Set<DayOfWeek> days =
                request.getDeliveryDays() == null
                        ? new HashSet<>()
                        : new HashSet<>(request.getDeliveryDays());
        boolean custom = request.getSubscriptionType() == SubscriptionType.CUSTOM;
        if (days.contains(null) || (custom && days.isEmpty()) || (!custom && !days.isEmpty())) {
            throw new ApiException("Provide deliveryDays only for CUSTOM schedules");
        }
        s.setDeliveryDays(days);
        s.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
        s.setNextDeliveryDate(DeliveryCalendar.next(s, s.getStartDate()));
        if (s.getNextDeliveryDate() == null)
            throw new ApiException("No deliveries within that date range");
        subscriptions.save(s);
        remind(s);
        return response(s);
    }

    @Override
    public Page<SubscriptionResponse> getUserSubscriptions(int page, int size) {
        return subscriptions
                .findByUserUserId(current.id(), Pages.of(page, size, "subscriptionId"))
                .map(this::response);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Override
    public Page<SubscriptionResponse> getAllSubscriptions(int page, int size) {
        return subscriptions.findAll(Pages.of(page, size, "subscriptionId")).map(this::response);
    }

    private Subscription editable(Long id) {
        Subscription s =
                subscriptions
                        .lockById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Subscription"));
        if (!current.isAdmin()) current.checkOwner(s.getUser());
        return s;
    }

    @Override
    public SubscriptionResponse pauseSubscription(Long id) {
        Subscription s = editable(id);
        if (s.getSubscriptionStatus() != SubscriptionStatus.ACTIVE)
            throw new ApiException("Only active subscriptions can be paused");
        s.setSubscriptionStatus(SubscriptionStatus.PAUSED);
        return response(s);
    }

    @Override
    public SubscriptionResponse resumeSubscription(Long id) {
        Subscription s = editable(id);
        if (s.getSubscriptionStatus() != SubscriptionStatus.PAUSED)
            throw new ApiException("Only paused subscriptions can resume");
        s.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
        advance(s, later(s.getNextDeliveryDate(), LocalDate.now(clock)));
        return response(s);
    }

    @Override
    public SubscriptionResponse cancelSubscription(Long id) {
        Subscription s = editable(id);
        if (s.getSubscriptionStatus() == SubscriptionStatus.COMPLETED
                || s.getSubscriptionStatus() == SubscriptionStatus.CANCELLED) {
            throw new ApiException("Subscription already ended");
        }
        s.setSubscriptionStatus(SubscriptionStatus.CANCELLED);
        s.setNextDeliveryDate(null);
        return response(s);
    }

    @Override
    public SubscriptionResponse renewSubscription(Long id, RenewRequest request) {
        Subscription s = editable(id);
        LocalDate today = LocalDate.now(clock);
        if (s.getSubscriptionStatus() == SubscriptionStatus.CANCELLED
                || !request.getEndDate().isAfter(s.getEndDate())
                || request.getEndDate().isBefore(today)
                || request.getEndDate().isAfter(today.plusYears(10))) {
            throw new ApiException("Choose a later end date for a non-cancelled subscription");
        }
        LocalDate from = s.getNextDeliveryDate();
        if (from == null) from = s.getEndDate().plusDays(1);
        s.setEndDate(request.getEndDate());
        if (s.getSubscriptionStatus() == SubscriptionStatus.COMPLETED)
            s.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
        advance(s, later(from, today));
        if (s.getNextDeliveryDate() == null)
            throw new ApiException("No matching date in renewal period");
        return response(s);
    }

    @Override
    public SubscriptionResponse skipDelivery(Long id, SkipRequest request) {
        Subscription s = editable(id);
        LocalDate date = request.getDeliveryDate();
        if (s.getSubscriptionStatus() != SubscriptionStatus.ACTIVE
                || date.isBefore(LocalDate.now(clock))
                || date.isBefore(s.getNextDeliveryDate())
                || !DeliveryCalendar.scheduled(s, date)) {
            throw new ApiException("Choose a scheduled, unprocessed date");
        }
        s.getSkips().add(date);
        advance(s, s.getNextDeliveryDate());
        return response(s);
    }

    @Override
    public void generateOrder(Long id, LocalDate today) {
        // Recheck eligibility while holding the row lock, even when several scheduler instances
        // run.
        Subscription s =
                subscriptions
                        .lockById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Subscription"));
        if (s.getSubscriptionStatus() != SubscriptionStatus.ACTIVE
                || s.getNextDeliveryDate().isAfter(today)) return;
        if (DeliveryCalendar.scheduled(s, today)
                && !orders.existsBySubscriptionSubscriptionIdAndExpectedDeliveryDate(id, today)) {
            orderService.placeSubscriptionOrder(s, today);
        }
        advance(s, today.plusDays(1));
    }

    private LocalDate later(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }

    private void advance(Subscription s, LocalDate from) {
        s.setNextDeliveryDate(DeliveryCalendar.next(s, from));
        if (s.getNextDeliveryDate() == null) s.setSubscriptionStatus(SubscriptionStatus.COMPLETED);
        else if (s.getSubscriptionStatus() == SubscriptionStatus.ACTIVE) remind(s);
    }

    private void remind(Subscription s) {
        notifications.send(
                s.getUser(),
                "Next milk delivery for subscription "
                        + s.getSubscriptionId()
                        + " is "
                        + s.getNextDeliveryDate());
    }

    private SubscriptionResponse response(Subscription s) {
        Product p = s.getProduct();
        BigDecimal cost = p.getPrice().multiply(BigDecimal.valueOf(s.getQuantity()));
        int remaining = 0;
        if (s.getNextDeliveryDate() != null) {
            LocalDate date = later(LocalDate.now(clock), s.getNextDeliveryDate());
            while (!date.isAfter(s.getEndDate())) {
                if (DeliveryCalendar.scheduled(s, date)) remaining++;
                date = date.plusDays(1);
            }
        }
        return new SubscriptionResponse(
                s.getSubscriptionId(),
                s.getUser().getUserId(),
                p.getProductId(),
                p.getProductName(),
                s.getQuantity(),
                s.getSubscriptionType(),
                s.getStartDate(),
                s.getEndDate(),
                s.getDeliverySlot(),
                s.getDeliveryAddress(),
                s.getSubscriptionStatus(),
                s.getNextDeliveryDate(),
                new HashSet<>(s.getDeliveryDays()),
                new HashSet<>(s.getSkips()),
                cost,
                cost.multiply(BigDecimal.valueOf(remaining)));
    }
}
