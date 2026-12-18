package com.dairyfarm.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.dairyfarm.entity.User;
import com.dairyfarm.enums.Role;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;

class JwtUtilTest {
    @Test
    void rejectsExpiredAndModifiedTokens() {
        Clock clock = mock(Clock.class);
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        when(clock.instant()).thenReturn(start);
        JwtUtil jwt = new JwtUtil();
        ReflectionTestUtils.setField(jwt, "clock", clock);
        ReflectionTestUtils.setField(jwt, "secret", "only-for-the-jwt-unit-test-32-characters");
        ReflectionTestUtils.setField(jwt, "expiration", 60000L);
        jwt.initialize();
        User user = new User();
        user.setUserId(11L);
        user.setRole(Role.ROLE_USER);
        String token = jwt.issue(user);
        String reset = jwt.issuePasswordReset(user);
        assertEquals("11", jwt.verifyPasswordReset(reset).getSubject());
        assertThrows(JwtException.class, () -> jwt.verify(reset));
        assertThrows(JwtException.class, () -> jwt.verifyPasswordReset(token));
        assertEquals("11", jwt.verify(token).getSubject());
        int signature = token.lastIndexOf('.') + 1;
        String modified =
                token.substring(0, signature)
                        + (token.charAt(signature) == 'a' ? 'b' : 'a')
                        + token.substring(signature + 1);
        assertThrows(JwtException.class, () -> jwt.verify(modified));
        when(clock.instant()).thenReturn(start.plusSeconds(61));
        assertThrows(ExpiredJwtException.class, () -> jwt.verify(token));
        when(clock.instant()).thenReturn(start.plusSeconds(601));
        assertThrows(ExpiredJwtException.class, () -> jwt.verifyPasswordReset(reset));
    }
}
