package com.dairyfarm;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.dairyfarm.config.SampleData;
import com.dairyfarm.dto.request.StockRequest;
import com.dairyfarm.entity.Product;
import com.dairyfarm.repository.CategoryRepository;
import com.dairyfarm.repository.ProductBatchRepository;
import com.dairyfarm.repository.ProductRepository;
import com.dairyfarm.service.ProductService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

@SpringBootTest(
        properties = {
            "spring.datasource.url=jdbc:h2:mem:democheck;MODE=MySQL",
            "spring.datasource.username=sa",
            "spring.datasource.password=",
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "app.cors.origins=https://shop.example.com",
            "SEED_SAMPLES=true"
        })
@ActiveProfiles({"test", "prod"})
@AutoConfigureMockMvc
@Transactional
class SampleDataTest {
    @Autowired SampleData samples;
    @Autowired CategoryRepository categories;
    @Autowired ProductRepository products;
    @Autowired ProductBatchRepository batches;
    @Autowired ProductService service;
    @Autowired Clock clock;
    @Autowired MockMvc mvc;

    @Test
    void demoProductsHaveSaleableBatchesAndArePublic() throws Exception {
        assertEquals(8, categories.count());
        assertEquals(10, products.count());
        assertEquals(10, batches.count());
        for (var batch : batches.findAll()) {
            var product = batch.getProduct();
            assertTrue(product.isAvailable());
            assertTrue(product.getPrice().signum() > 0);
            assertFalse(product.getUnit().isBlank());
            assertTrue(product.getImageUrl().matches("/images/[a-z0-9-]+\\.webp"));
            assertTrue(batch.getQuantity() > 0);
            assertEquals(batch.getQuantity(), product.getStockQuantity());
            assertTrue(batch.getExpiryDate().isAfter(LocalDate.now(clock)));
        }
        mvc.perform(get("/api/products/available").header("Origin", "https://shop.example.com"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://shop.example.com"))
                .andExpect(jsonPath("$.page.totalElements").value(10));
        mvc.perform(get("/api/products/search").param("name", "cheese"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].imageUrl").value("/images/cheese.webp"));
    }

    @Test
    void partialCatalogAndRestartsPreserveEditedProductsAndStock() {
        Product milk = product("Cow Milk");
        milk.getCategory().setCategoryName("MILK");
        milk.setProductName("Cow milk");
        milk.setPrice(new BigDecimal("78.50"));
        milk.setAvailable(false);
        service.updateStock(milk.getProductId(), new StockRequest(3, null, null));
        Long soldOut = product("Butter").getProductId();
        service.updateStock(soldOut, new StockRequest(0, null, null));

        Product cheese = product("Cheese");
        batches.deleteAll(batches.findByProductProductIdOrderByExpiryDateAscBatchIdAsc(
                cheese.getProductId()));
        products.delete(cheese);
        categories.delete(cheese.getCategory());
        products.flush();
        assertEquals(9, products.count());
        assertEquals(7, categories.count());

        samples.run();
        samples.run();

        assertEquals(8, categories.count());
        assertEquals(10, products.count());
        assertEquals(10, batches.count());
        assertTrue(product("Cheese").getStockQuantity() > 0);
        var edited = service.getProductById(milk.getProductId());
        assertEquals("MILK", edited.getCategory().getCategoryName());
        assertEquals(new BigDecimal("78.50"), edited.getPrice());
        assertFalse(edited.isAvailable());
        assertEquals(3, edited.getStockQuantity());
        assertEquals(0, service.getProductById(soldOut).getStockQuantity());
    }

    private Product product(String name) {
        return products.findAll().stream()
                .filter(p -> p.getProductName().equals(name))
                .findFirst()
                .orElseThrow();
    }
}
