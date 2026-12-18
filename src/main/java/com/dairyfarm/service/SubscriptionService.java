package com.dairyfarm.service;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;

import org.springframework.data.domain.Page;

import java.time.LocalDate;

public interface SubscriptionService {
    SubscriptionResponse createSubscription(SubscriptionRequest request);

    Page<SubscriptionResponse> getUserSubscriptions(int page, int size);

    Page<SubscriptionResponse> getAllSubscriptions(int page, int size);

    SubscriptionResponse pauseSubscription(Long id);

    SubscriptionResponse resumeSubscription(Long id);

    SubscriptionResponse cancelSubscription(Long id);

    SubscriptionResponse renewSubscription(Long id, RenewRequest request);

    SubscriptionResponse skipDelivery(Long id, SkipRequest request);

    void generateOrder(Long id, LocalDate today);
}
