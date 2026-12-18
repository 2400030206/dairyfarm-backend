package com.dairyfarm.dto.request;

import jakarta.validation.constraints.*;

import lombok.*;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BatchRequest {
    @NotNull
    @Positive
    @Max(10000000)
    private Integer quantity;

    @NotNull private LocalDate manufacturingDate;

    @NotNull private LocalDate expiryDate;
}
