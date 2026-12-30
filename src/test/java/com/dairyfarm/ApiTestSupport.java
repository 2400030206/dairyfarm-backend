package com.dairyfarm;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

@SpringBootTest(
        properties = {
            "spring.datasource.url=jdbc:h2:mem:dairy-${random.uuid};MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
            "spring.datasource.username=sa",
            "spring.datasource.password=",
            "spring.jpa.hibernate.ddl-auto=create-drop"
        })
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class ApiTestSupport {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    MvcResult send(String method, String path, String token, String body, int expected)
            throws Exception {
        var req =
                request(HttpMethod.valueOf(method), "/api" + path).contentType("application/json");
        if (token != null) req.header("Authorization", "Bearer " + token);
        if (body != null) req.content(body);
        var result = mvc.perform(req).andReturn();
        assertEquals(
                expected,
                result.getResponse().getStatus(),
                () -> method + " " + path + " " + result.getResolvedException());
        return result;
    }

    JsonNode api(String method, String path, String token, String body) throws Exception {
        return mapper.readTree(
                send(method, path, token, body, 200).getResponse().getContentAsByteArray());
    }

    String registration(String email) {
        return """
        {"fullName":"Riya Sharma","email":"%s","mobileNumber":"9876543210",
        "password":"CustomerPass1","confirmPassword":"CustomerPass1"}
        """
                .formatted(email)
                .trim();
    }

    String login(String email, String password) throws Exception {
        return api(
                        "POST",
                        "/auth/login",
                        null,
                        "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}")
                .get("token")
                .asText();
    }

    String customer() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        api("POST", "/auth/register", null, registration(email));
        return login(email, "CustomerPass1");
    }

    String admin() throws Exception {
        return login("admin@example.test", "TestAdmin123!");
    }

    long address(String token) throws Exception {
        return api(
                        "POST",
                        "/addresses",
                        token,
                        """
{"fullName":"Riya","phoneNumber":"9876543210","street":"Park Lane","houseNumber":"1",
 "city":"Pune","state":"Maharashtra","pincode":"411001","defaultAddress":true}
""")
                .get("addressId")
                .asLong();
    }

    String cart(String token, long productId, int quantity) throws Exception {
        api(
                "POST",
                "/cart/add",
                token,
                "{\"productId\":" + productId + ",\"quantity\":" + quantity + "}");
        return """
        {"addressId":%d,"paymentMethod":"CASH_ON_DELIVERY","deliverySlot":"MORNING","expectedDeliveryDate":"%s"}
        """
                .formatted(address(token), LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(1));
    }

    long product(String token, int count) throws Exception {
        return api(
                        "POST",
                        "/admin/products",
                        token,
                        """
{"productName":"%s","categoryId":1,"unit":"litre","stockQuantity":%d,"price":52,"available":true,"expiryDate":"%s"}
"""
                                .formatted(UUID.randomUUID(), count, LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(4)))
                .get("productId")
                .asLong();
    }

    int stock(long product) throws Exception {
        return api("GET", "/products/" + product, null, null).get("stockQuantity").asInt();
    }
}
