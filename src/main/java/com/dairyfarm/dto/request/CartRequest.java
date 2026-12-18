package com.dairyfarm.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.*;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CartRequest {
    @NotNull
    @Positive
    @Schema(example = "1")
    private Long productId;

    @NotNull
    @Min(1)
    @Max(10000)
    @Schema(example = "2")
    private Integer quantity;
}
