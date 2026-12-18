package com.dairyfarm;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.dairyfarm.enums.Role;
import com.dairyfarm.repository.UserRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SecurityTest extends ApiTestSupport {
    @Autowired UserRepository users;

    @Test
    void registrationAndRoles() throws Exception {
        assertEquals(1, users.countByRole(Role.ROLE_ADMIN));
        assertFalse(admin().isBlank());
        var body = registration("one@example.com");
        send("POST", "/auth/register", null, body.replace("}", ",\"role\":\"ROLE_ADMIN\"}"), 400);
        var account = api("POST", "/auth/register", null, body);
        assertEquals("ROLE_USER", account.get("role").asText());
        assertFalse(account.has("password"));
        send("POST", "/auth/register", null, registration("ONE@example.com"), 409);
        send(
                "POST",
                "/auth/login",
                null,
                "{\"email\":\"one@example.com\",\"password\":\"wrong\"}",
                401);
        String token = login("one@example.com", "CustomerPass1");
        send("POST", "/admin/products", token, "{}", 403);
        send("GET", "/admin/users", null, null, 401);
        send("GET", "/users/profile", "broken", null, 401);
        send("GET", "/users/profile", admin(), null, 403);
    }

    @Test
    void swaggerHasBearerAndPublicLogin() throws Exception {
        var result = mvc.perform(get("/v3/api-docs")).andReturn();
        var docs = mapper.readTree(result.getResponse().getContentAsByteArray());
        assertEquals("bearer", docs.at("/components/securitySchemes/bearerAuth/scheme").asText());
        assertTrue(docs.at("/paths/~1api~1auth~1login/post/security").isMissingNode());
    }

    @Test
    void onlyConfiguredReactOriginsMayPreflight() throws Exception {
        for (String origin :
                java.util.List.of(
                        "http://localhost:3000",
                        "http://localhost:5173",
                        "https://unknown.example")) {
            var result =
                    mvc.perform(
                                    org.springframework.test.web.servlet.request
                                            .MockMvcRequestBuilders.options("/api/cart/add")
                                            .header("Origin", origin)
                                            .header("Access-Control-Request-Method", "POST")
                                            .header(
                                                    "Access-Control-Request-Headers",
                                                    "authorization,content-type"))
                            .andReturn()
                            .getResponse();
            if (origin.startsWith("http://localhost")) {
                assertEquals(200, result.getStatus());
                assertEquals(origin, result.getHeader("Access-Control-Allow-Origin"));
            } else {
                assertEquals(403, result.getStatus());
            }
        }
    }
}
