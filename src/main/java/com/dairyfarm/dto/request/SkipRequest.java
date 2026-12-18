package com.dairyfarm.dto.request;

import jakarta.validation.constraints.*;

import lombok.*;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SkipRequest {
    @NotNull private LocalDate deliveryDate;
}
