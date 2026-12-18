package com.dairyfarm.security;

import com.dairyfarm.entity.User;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;

import jakarta.annotation.PostConstruct;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

@Component
public class JwtUtil {
    @Value("${app.jwt.secret}")
    private String secret;

    @Value("${app.jwt.expiration}")
    private long expiration;

    @Autowired private Clock clock;
    private SecretKey key;

    @PostConstruct
    void initialize() {
        key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        secret = null;
    }

    public String issue(User user) {
        Instant now = clock.instant();
        return Jwts.builder()
                .issuer("DairyFarm")
                .subject(user.getUserId().toString())
                .claim("role", user.getRole().name())
                .claim("version", user.getTokenVersion())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(expiration)))
                .signWith(key)
                .compact();
    }

    public Claims verify(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .requireIssuer("DairyFarm")
                .clock(() -> Date.from(clock.instant()))
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String issuePasswordReset(User user) {
        Instant now = clock.instant();
        return Jwts.builder()
                .issuer("DairyFarmPasswordReset")
                .id(UUID.randomUUID().toString())
                .subject(user.getUserId().toString())
                .claim("version", user.getTokenVersion())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(600)))
                .signWith(key)
                .compact();
    }

    public Claims verifyPasswordReset(String token) {
        // The session filter requires a different issuer. Neither token can substitute for the other.
        return Jwts.parser()
                .verifyWith(key)
                .requireIssuer("DairyFarmPasswordReset")
                .clock(() -> Date.from(clock.instant()))
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
