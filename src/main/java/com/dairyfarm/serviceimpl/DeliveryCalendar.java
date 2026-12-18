package com.dairyfarm.serviceimpl;

import com.dairyfarm.entity.*;
import com.dairyfarm.entity.Subscription;
import com.dairyfarm.repository.*;
import com.dairyfarm.service.*;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public final class DeliveryCalendar {
    private DeliveryCalendar() {}

    public static boolean scheduled(Subscription s, LocalDate date) {
        if (date.isBefore(s.getStartDate())
                || date.isAfter(s.getEndDate())
                || s.getSkips().contains(date)) return false;
        long days = ChronoUnit.DAYS.between(s.getStartDate(), date);
        return switch (s.getSubscriptionType()) {
            case DAILY -> true;
            case ALTERNATE_DAY -> days % 2 == 0;
            case WEEKLY -> days % 7 == 0;
            case CUSTOM -> s.getDeliveryDays().contains(date.getDayOfWeek());
        };
    }

    public static LocalDate next(Subscription s, LocalDate from) {
        LocalDate date = from.isBefore(s.getStartDate()) ? s.getStartDate() : from;
        while (!date.isAfter(s.getEndDate())) {
            if (scheduled(s, date)) return date;
            date = date.plusDays(1);
        }
        return null;
    }
}
