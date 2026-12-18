package com.dairyfarm.service;

import com.dairyfarm.exception.ApiException;
import com.dairyfarm.repository.UserRepository;
import com.dairyfarm.security.JwtUtil;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.*;

@Service
public class PasswordResetMail {
    private static final Logger log = LoggerFactory.getLogger(PasswordResetMail.class);
    @Autowired private UserRepository users;
    @Autowired private JwtUtil jwt;
    @Autowired private Clock clock;
    @Autowired(required = false) private JavaMailSender sender;
    @Value("${app.reset.from:}") private String from;

    private final String resetPage;
    private final Map<String, Long> nextRequest = new HashMap<>();
    private final ExecutorService queue = new ThreadPoolExecutor(
            2, 2, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(64));

    @Autowired
    public PasswordResetMail(Environment environment,
            @Value("${app.reset.frontend-url:}") String frontendUrl) {
        // Never build links from untrusted request headers.
        boolean local = environment.matchesProfiles("local & !prod");
        String origin = frontendUrl.isBlank() && local ? "http://localhost:5173" : frontendUrl.trim();
        if (origin.isEmpty()) {
            resetPage = null;
            return;
        }
        URI url = URI.create(origin);
        boolean loopback = local && "http".equals(url.getScheme())
                && ("localhost".equals(url.getHost()) || "127.0.0.1".equals(url.getHost()));
        if (url.getHost() == null || url.getUserInfo() != null || url.getQuery() != null
                || url.getFragment() != null || !url.getPath().matches("/?")
                || (!loopback && !"https".equals(url.getScheme()))) {
            throw new IllegalArgumentException("Set RESET_FRONTEND_URL to the HTTPS storefront origin.");
        }
        resetPage = url.resolve("/reset-password").toASCIIString();
    }

    public synchronized void request(String email) {
        if (sender == null || from.isBlank() || resetPage == null) {
            throw new ApiException(503, "Password reset email is unavailable. Please contact support.");
        }
        long now = clock.millis();
        if (nextRequest.getOrDefault(email, 0L) > now) return;
        nextRequest.values().removeIf(until -> until <= now);
        if (nextRequest.size() >= 5000) throw new ApiException(429, "Please try again in a minute.");
        try {
            // Known and unknown addresses follow the same public request path.
            queue.execute(() -> send(email));
            nextRequest.put(email, now + 60_000);
        } catch (RejectedExecutionException e) {
            throw new ApiException(429, "Please try again in a minute.");
        }
    }

    private void send(String email) {
        try {
            var user = users.findByEmail(email).orElse(null);
            if (user == null || !user.getEmail().equals(email)) return;
            String link = resetPage + "#token=" + jwt.issuePasswordReset(user);
            var message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(user.getEmail());
            message.setSubject("Reset your DairyConnect password");
            message.setText("Open this private link to choose a new password.\n\n" + link
                    + "\n\nIt expires in 10 minutes. If you didn’t request a reset, ignore this email.");
            sender.send(message);
        } catch (RuntimeException e) {
            log.warn("Password reset email failed ({})", e.getClass().getSimpleName());
        }
    }

    @PreDestroy
    void stop() {
        queue.shutdownNow();
    }
}
