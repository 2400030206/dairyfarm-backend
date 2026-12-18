package com.dairyfarm;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Clock;
import java.time.LocalDate;

class CatalogTest extends ApiTestSupport {
    @Autowired Clock clock;

    @Test
    void datesStockAndManualAvailability() throws Exception {
        String admin = admin();
        long id =
                api(
                                "POST",
                                "/admin/products",
                                admin,
                                """
{"productName":"Test milk","categoryId":1,"price":50,"stockQuantity":2,"available":true,"unit":"litre"}
""")
                        .get("productId")
                        .asLong();
        String url = "/admin/products/" + id;
        api("PATCH", url + "/availability", admin, "{\"available\":false}");
        var updated = api("PATCH", url + "/stock", admin, "{\"addQuantity\":2}");
        assertFalse(updated.get("available").asBoolean());
        assertEquals(4, updated.get("stockQuantity").asInt());
        api("PATCH", url + "/price", admin, "{\"price\":59}");
        assertEquals(59, api("GET", "/products/" + id, null, null).get("price").asInt());
        send("PATCH", url + "/stock", admin, "{\"stockQuantity\":-1}", 400);
        LocalDate date = LocalDate.now(clock).minusDays(2);
        send(
                "POST",
                url + "/batches",
                admin,
                """
                {"quantity":2,"manufacturingDate":"%s","expiryDate":"%s"}
                """
                        .formatted(date, date),
                400);
        var result = api("GET", "/products/search?name=Test&available=true", null, null);
        assertEquals(0, result.at("/page/totalElements").asInt());
    }

    @Test
    void correctingExpiryRemovesStockAndPreventsRelabelling() throws Exception {
        String admin = admin();
        long product = product(admin, 3);
        String url = "/admin/products/" + product + "/batches";
        long batch = api("GET", url, admin, null).at("/0/batchId").asLong();
        LocalDate today = LocalDate.now(clock);
        String correction =
                "{\"manufacturingDate\":\""
                        + today.minusDays(2)
                        + "\",\"expiryDate\":\""
                        + today.minusDays(1)
                        + "\"}";
        api("PATCH", url + "/" + batch, admin, correction);
        assertEquals(0, stock(product));
        send(
                "PATCH",
                url + "/" + batch,
                admin,
                correction.replace(today.minusDays(1).toString(), today.toString()),
                400);
    }
}
