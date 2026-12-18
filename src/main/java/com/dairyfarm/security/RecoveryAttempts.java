package com.dairyfarm.security;

import com.dairyfarm.exception.ApiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;

@Component
public class RecoveryAttempts {
    @Autowired private Clock clock;
    private final Map<String, Integer> counts = new HashMap<>();
    private long windowEnds;

    // Bound memory as well as the number of attempts per account on this server.
    public synchronized void check(String email) {
        long now = clock.millis();
        if (now >= windowEnds) {
            counts.clear();
            windowEnds = now + 60_000;
        }
        if ((!counts.containsKey(email) && counts.size() >= 10_000)
                || counts.getOrDefault(email, 0) >= 5) {
            throw new ApiException(429, "Too many attempts. Try again in a minute.");
        }
        counts.merge(email, 1, Integer::sum);
    }
}
