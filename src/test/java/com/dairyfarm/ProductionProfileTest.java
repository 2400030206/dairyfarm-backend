package com.dairyfarm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dairyfarm.repository.ProductRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
        properties = {
            "spring.datasource.url=jdbc:h2:mem:prodcheck;MODE=MySQL",
            "spring.datasource.username=sa",
            "spring.datasource.password=",
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "app.cors.origins=https://shop.example.com"
        })
@ActiveProfiles({"test", "prod"})
@AutoConfigureMockMvc
class ProductionProfileTest {
    @Autowired private MockMvc mvc;
    @Autowired private ProductRepository products;

    @Test
    void productionHidesDocumentationAndDoesNotSeedDemoStock() throws Exception {
        assertEquals(0, products.count());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isNotFound());
        mvc.perform(get("/api/products")).andExpect(status().isOk());
    }
}
