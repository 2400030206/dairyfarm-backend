package com.dairyfarm.dto.response;

import lombok.*;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BatchResponse {
    private Long batchId;

    private Long productId;

    private int quantity;

    private LocalDate manufacturingDate;

    private LocalDate expiryDate;

    private boolean expired;
}
