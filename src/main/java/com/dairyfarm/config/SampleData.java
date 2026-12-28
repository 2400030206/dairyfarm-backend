package com.dairyfarm.config;

import com.dairyfarm.dto.request.ProductRequest;
import com.dairyfarm.entity.Category;
import com.dairyfarm.repository.CategoryRepository;
import com.dairyfarm.repository.ProductRepository;
import com.dairyfarm.service.ProductService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;

@Component
@ConditionalOnProperty(name = "app.seed-samples", havingValue = "true")
public class SampleData implements CommandLineRunner {
    @Autowired private ProductRepository products;
    @Autowired private CategoryRepository categories;
    @Autowired private ProductService service;
    @Autowired private Clock clock;

    @Override
    @Transactional
    public void run(String... args) {
        Long milk = category("Milk");
        add("Cow Milk", milk, 52, "litre", 50, 7, "Creamy cow milk for tea, coffee and cereal.");
        add("Buffalo Milk", milk, 65, "litre", 40, 7, "Rich milk for homemade curd and sweets.");
        add("Organic A2 Milk", milk, 90, "litre", 30, 7, "Full-bodied A2 cow milk.");
        add("Toned Milk", milk, 45, "litre", 50, 7, "A lighter milk for everyday use.");
        add("Curd", category("Curd"), 70, "kg", 35, 10, "Thick, tangy curd for raita and lassi.");
        add("Ghee", category("Ghee"), 650, "litre", 20, 180, "Golden ghee for cooking and tempering.");
        add("Paneer", category("Paneer"), 380, "kg", 25, 7, "Soft paneer for curries and grilling.");
        add("Butter", category("Butter"), 500, "kg", 30, 60, "Creamy butter for toast and baking.");
        add("Cheese", category("Cheese"), 540, "kg", 20, 45, "Mild cheese for sandwiches and melts.");
        add("Buttermilk", category("Buttermilk"), 40, "litre", 40, 7, "Light, tangy buttermilk. Serve chilled.");
        category("Yogurt");
    }

    private Long category(String name) {
        return categories.findByCategoryNameIgnoreCase(name)
                .orElseGet(() -> categories.save(new Category(null, name)))
                .getCategoryId();
    }

    private void add(String name, Long categoryId, int price, String unit, int quantity,
                     int shelfLifeDays, String description) {
        // Existing batches, including sold-out and expired stock, belong to the administrator.
        if (products.existsByProductNameIgnoreCase(name)) return;
        String image = "/images/" + name.toLowerCase(Locale.ROOT).replace(' ', '-') + ".webp";
        service.addProduct(
                new ProductRequest(
                        name,
                        description,
                        categoryId,
                        BigDecimal.valueOf(price),
                        quantity,
                        unit,
                        image,
                        true,
                        LocalDate.now(clock).plusDays(shelfLifeDays)));
    }
}
