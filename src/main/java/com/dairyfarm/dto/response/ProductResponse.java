package com.dairyfarm.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductResponse {
    private Long productId;

    private String productName;

    private String description;

    private CategoryResponse category;

    private BigDecimal price;

    private int stockQuantity;

    private String unit;

    private String imageUrl;

    private boolean available;

    private Instant createdAt;

    private Instant updatedAt;
}
