package com.dairyfarm.enums;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;

public enum DeliverySlot {
    MORNING(6),
    EVENING(17);

    private final LocalTime start;

    DeliverySlot(int hour) {
        this.start = LocalTime.of(hour, 0);
    }

    public boolean available(LocalDate date, Clock clock) {
        return date.atTime(start).atZone(clock.getZone()).toInstant().isAfter(clock.instant());
    }
}
