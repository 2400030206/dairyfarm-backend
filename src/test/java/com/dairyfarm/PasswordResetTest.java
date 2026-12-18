package com.dairyfarm;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.dairyfarm.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

@TestPropertySource(properties = {
    "app.reset.from=sender@example.test", "app.reset.frontend-url=https://shop.example.test"
})
class PasswordResetTest extends ApiTestSupport {
    private static final String REQUEST = "/auth/forgot-password";
    private static final String VERIFY = "/auth/verify-reset-link";
    private static final String RESET = "/auth/reset-password";
    private static final String NEW_PASSWORD = "NewCustomerPassword9";
    @MockitoBean JavaMailSender sender;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;

    private String email() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        api("POST", "/auth/register", null, registration(email));
        return email;
    }

    private void request(String email) throws Exception {
        String body = mapper.writeValueAsString(Map.of("email", email));
        assertEquals("", send("POST", REQUEST, null, body, 202).getResponse().getContentAsString());
    }

    private String issue(String email) throws Exception {
        request(email.toUpperCase(java.util.Locale.ROOT));
        var message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender, timeout(5000)).send(message.capture());
        assertArrayEquals(new String[]{email}, message.getValue().getTo());
        var match = Pattern.compile("https://shop\\.example\\.test/reset-password#token=([\\w.-]+)")
                .matcher(message.getValue().getText());
        assertTrue(match.find());
        return match.group(1);
    }

    private String proof(String token) throws Exception {
        return mapper.writeValueAsString(Map.of("token", token));
    }

    private String body(String email, String token) throws Exception {
        return mapper.writeValueAsString(Map.of("email", email, "token", token,
                "newPassword", NEW_PASSWORD, "confirmPassword", NEW_PASSWORD));
    }

    @Test
    void requestsDoNotExposeAccountStatusOrSpamTheMailbox() throws Exception {
        String email = email();
        issue(email);
        request(email);
        request("missing@example.test");
        send("POST", REQUEST, null, "{\"email\":\"invalid\"}", 400);
        verify(sender, after(500).times(1)).send(any(SimpleMailMessage.class));
    }

    @Test
    void customerResetConsumesLinkAndInvalidatesSessions() throws Exception {
        String email = email();
        String oldToken = login(email, "CustomerPass1");
        String token = issue(email);
        assertEquals(email, api("POST", VERIFY, null, proof(token)).get("email").asText());
        send("GET", "/users/profile", token, null, 401);
        send("POST", RESET, null, body(email, token), 204);
        send("POST", RESET, null, body(email, token), 400);
        send("POST", VERIFY, null, proof(token), 400);
        send("GET", "/users/profile", oldToken, null, 401);
        send("POST", "/auth/login", null, mapper.writeValueAsString(
                Map.of("email", email, "password", "CustomerPass1")), 401);
        assertTrue(encoder.matches(NEW_PASSWORD, users.findByEmail(email).orElseThrow().getPassword()));
        send("GET", "/users/profile", login(email, NEW_PASSWORD), null, 200);
    }

    @Test
    void invalidProofOrPasswordCannotChangeAnAccount() throws Exception {
        String email = email();
        String other = email();
        String token = issue(email);
        send("POST", RESET, null, body(other, token), 400);
        send("POST", RESET, null, body(email, login(email, "CustomerPass1")), 400);
        send("POST", RESET, null, body(email, ""), 400);
        send("POST", VERIFY, null, proof("invalid"), 400);
        send("POST", RESET, null, body(email, "invalid"), 400);
        send("POST", RESET, null, body(email, token).replace(NEW_PASSWORD, "onlylowercase"), 400);
        send("POST", RESET, null, body(email, token).replaceFirst(NEW_PASSWORD, "AnotherPassword3"), 400);
        send("POST", RESET, null, body(email, token).replace(NEW_PASSWORD, "Aa1" + "é".repeat(40)), 400);
        assertNotNull(login(email, "CustomerPass1"));
        assertNotNull(login(other, "CustomerPass1"));
    }

    @Test
    void onlyOneConcurrentSubmissionSucceeds() throws Exception {
        String email = email();
        String body = body(email, issue(email));
        var pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> attempt = () -> mvc.perform(MockMvcRequestBuilders.post("/api" + RESET)
                    .contentType("application/json").content(body)).andReturn().getResponse().getStatus();
            var a = pool.submit(attempt);
            var b = pool.submit(attempt);
            assertEquals(List.of(204, 400), List.of(a.get(10, TimeUnit.SECONDS),
                    b.get(10, TimeUnit.SECONDS)).stream().sorted().toList());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void swaggerDocumentsTheThreePublicEndpoints() throws Exception {
        var docs = mvc.perform(MockMvcRequestBuilders.get("/v3/api-docs")).andReturn().getResponse();
        var paths = mapper.readTree(docs.getContentAsByteArray()).get("paths");
        for (String path : List.of(REQUEST, VERIFY, RESET)) {
            assertFalse(paths.get("/api" + path).get("post").has("security"));
        }
        assertTrue(paths.get("/api" + REQUEST).get("post").get("responses").has("202"));
        assertTrue(paths.get("/api" + RESET).get("post").get("responses").has("204"));
    }
}
