package com.dairyfarm.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.*;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class QuantityRequest {
    @NotNull
    @Min(1)
    @Max(10000)
    @Schema(example = "2")
    private Integer quantity;
}
