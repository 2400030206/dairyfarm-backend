package com.dairyfarm.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.*;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductRequest {
    @NotBlank
    @Size(max = 150)
    @Schema(example = "Fresh Milk")
    private String productName;

    @Size(max = 2000)
    private String description;

    @NotNull
    @Positive
    @Schema(example = "1")
    private Long categoryId;

    @NotNull
    @DecimalMin("0.01")
    @Digits(integer = 12, fraction = 2)
    @Schema(example = "52.00")
    private BigDecimal price;

    @NotNull
    @Min(0)
    @Max(10000000)
    @Schema(example = "100")
    private Integer stockQuantity;

    @NotBlank
    @Size(max = 50)
    @Schema(example = "litre")
    private String unit;

    @Size(max = 1000)
    @Pattern(regexp = "https?://.+|/images/[a-z0-9-]+\\.webp")
    @Schema(example = "https://example.com/milk.jpg")
    private String imageUrl;

    @NotNull
    @Schema(example = "true")
    private Boolean available;

    private LocalDate expiryDate;
}
