package com.dairyfarm.dto.request;

import jakarta.validation.constraints.*;

import lombok.*;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StockRequest {
    @Min(0)
    @Max(10000000)
    private Integer stockQuantity;

    @Positive
    @Max(10000000)
    private Integer addQuantity;

    private LocalDate expiryDate;
}
