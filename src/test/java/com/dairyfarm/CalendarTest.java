package com.dairyfarm;

import static org.junit.jupiter.api.Assertions.*;

import com.dairyfarm.entity.Subscription;
import com.dairyfarm.enums.SubscriptionType;
import com.dairyfarm.serviceimpl.DeliveryCalendar;

import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.Set;

class CalendarTest {
    @Test
    void weeklyAndCustomDatesRespectSkipsAndEndDate() {
        var monday = LocalDate.of(2026, 1, 5);
        var plan = new Subscription();
        plan.setStartDate(monday);
        plan.setEndDate(monday.plusDays(8));
        plan.setSkips(Set.of(monday));
        plan.setDeliveryDays(Set.of(DayOfWeek.FRIDAY));
        plan.setSubscriptionType(SubscriptionType.WEEKLY);
        assertEquals(monday.plusDays(7), DeliveryCalendar.next(plan, monday));
        plan.setSubscriptionType(SubscriptionType.CUSTOM);
        assertEquals(monday.plusDays(4), DeliveryCalendar.next(plan, monday));
        assertNull(DeliveryCalendar.next(plan, monday.plusDays(5)));
        plan.setSubscriptionType(SubscriptionType.DAILY);
        assertEquals(monday.plusDays(1), DeliveryCalendar.next(plan, monday));
    }
}
