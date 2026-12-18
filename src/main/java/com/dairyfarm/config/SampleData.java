package com.dairyfarm.config;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.entity.Category;
import com.dairyfarm.repository.*;
import com.dairyfarm.service.ProductService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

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
        if (categories.count() != 0 || products.count() != 0) return;
        for (String name :
                List.of(
                        "Milk",
                        "Curd",
                        "Ghee",
                        "Paneer",
                        "Butter",
                        "Cheese",
                        "Buttermilk",
                        "Yogurt")) {
            categories.save(new Category(null, name));
        }
        add("Cow Milk", "Milk", "52", "litre");
        add("Buffalo Milk", "Milk", "65", "litre");
        add("Organic A2 Milk", "Milk", "90", "litre");
        add("Toned Milk", "Milk", "45", "litre");
        add("Curd", "Curd", "70", "kg");
        add("Ghee", "Ghee", "650", "litre");
        add("Paneer", "Paneer", "380", "kg");
        add("Butter", "Butter", "500", "kg");
    }

    private void add(String name, String category, String price, String unit) {
        Long id = categories.findByCategoryNameIgnoreCase(category).orElseThrow().getCategoryId();
        service.addProduct(
                new ProductRequest(
                        name,
                        "Sample product",
                        id,
                        new BigDecimal(price),
                        50,
                        unit,
                        null,
                        true,
                        LocalDate.now(clock).plusDays(7)));
    }
}
