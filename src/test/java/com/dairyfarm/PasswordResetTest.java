package com.dairyfarm;

import static org.junit.jupiter.api.Assertions.*;

import com.dairyfarm.repository.UserRepository;
import com.dairyfarm.security.RecoveryKeys;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

class PasswordResetTest extends ApiTestSupport {
    private static final String KEY = "/users/recovery-key";
    private static final String RESET = "/auth/reset-password";
    private static final String NEW_PASSWORD = "NewCustomerPassword9";
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;

    private String createKey(String token, String password) throws Exception {
        String body = mapper.writeValueAsString(Map.of("currentPassword", password));
        var result = send("POST", KEY, token, body, 200).getResponse();
        assertTrue(result.getHeader("Cache-Control").contains("no-store"));
        String key = mapper.readTree(result.getContentAsByteArray()).get("recoveryKey").asText();
        assertTrue(key.matches("[A-Z2-9]{4}(-[A-Z2-9]{4}){7}"));
        return key;
    }

    private String resetBody(String email, String key) throws Exception {
        return mapper.writeValueAsString(Map.of("email", email, "recoveryKey", key,
                "newPassword", NEW_PASSWORD, "confirmPassword", NEW_PASSWORD));
    }

    @Test
    void customerResetConsumesKeyAndInvalidatesSessions() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        api("POST", "/auth/register", null, registration(email));
        String token = login(email, "CustomerPass1");
        String key = createKey(token, "CustomerPass1");
        assertEquals(RecoveryKeys.hash(key), users.findByEmail(email).orElseThrow().getRecoveryKeyHash());
        assertFalse(api("GET", "/users/profile", token, null).has("recoveryKeyHash"));
        String body = resetBody(email.toUpperCase(Locale.ROOT), key.toLowerCase(Locale.ROOT));
        send("POST", RESET, null, body, 204);
        send("POST", RESET, null, body, 400);
        send("GET", "/users/profile", token, null, 401);
        send("POST", "/auth/login", null, mapper.writeValueAsString(
                Map.of("email", email, "password", "CustomerPass1")), 401);
        var saved = users.findByEmail(email).orElseThrow();
        assertNull(saved.getRecoveryKeyHash());
        assertTrue(encoder.matches(NEW_PASSWORD, saved.getPassword()));
        send("GET", "/users/profile", login(email, NEW_PASSWORD), null, 200);
    }

    @Test
    void mustAuthenticateToIssueKeyAndProveOwnershipToReset() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        api("POST", "/auth/register", null, registration(email));
        String token = login(email, "CustomerPass1");
        String wrongPassword = "{\"currentPassword\":\"wrong\"}";
        send("POST", KEY, null, wrongPassword, 401);
        send("POST", KEY, token, wrongPassword, 400);
        String old = createKey(token, "CustomerPass1");
        String key = createKey(token, "CustomerPass1");
        assertNotEquals(old, key);
        String wrong = send("POST", RESET, null, resetBody(email, old), 400).getResponse().getContentAsString();
        String unknown = send("POST", RESET, null, resetBody("missing@example.test", key), 400)
                .getResponse().getContentAsString();
        assertEquals(mapper.readTree(wrong).get("message"), mapper.readTree(unknown).get("message"));
        send("POST", RESET, null, resetBody("invalid", key), 400);
        send("POST", RESET, null, resetBody(email, ""), 400);
        send("POST", RESET, null, resetBody(email, key).replace(NEW_PASSWORD, "onlylowercase"), 400);
        send("POST", RESET, null, resetBody(email, key).replaceFirst(NEW_PASSWORD, "AnotherPassword3"), 400);
        send("POST", RESET, null, resetBody(email, key).replace(NEW_PASSWORD, "Aa1" + "é".repeat(40)), 400);
        send("GET", "/users/profile", token, null, 200);
        send("POST", RESET, null, resetBody(email, key), 204);
    }

    @Test
    void concurrentUseOfOneKeyOnlySucceedsOnce() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        api("POST", "/auth/register", null, registration(email));
        String body = resetBody(email, createKey(login(email, "CustomerPass1"), "CustomerPass1"));
        var pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> attempt = () -> mvc.perform(
                    org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                            .post("/api" + RESET).contentType("application/json").content(body))
                    .andReturn().getResponse().getStatus();
            var a = pool.submit(attempt);
            var b = pool.submit(attempt);
            assertEquals(List.of(204, 400), List.of(a.get(10, TimeUnit.SECONDS),
                    b.get(10, TimeUnit.SECONDS)).stream().sorted().toList());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void repeatedInvalidAttemptsAreLimited() throws Exception {
        String body = resetBody(UUID.randomUUID() + "@example.test", RecoveryKeys.create());
        for (int i = 0; i < 5; i++) send("POST", RESET, null, body, 400);
        send("POST", RESET, null, body, 429);
    }

    @Test
    void swaggerDocumentsPublicResetAndPrivateKeyCreation() throws Exception {
        var response = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/v3/api-docs")).andReturn().getResponse();
        var paths = mapper.readTree(response.getContentAsByteArray()).get("paths");
        assertTrue(paths.get("/api" + RESET).get("post").get("responses").has("204"));
        assertFalse(paths.get("/api" + RESET).get("post").has("security"));
        assertTrue(paths.get("/api" + KEY).get("post").has("security"));
    }
}
