package com.dairyfarm.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ErrorResponse {
    private int status;

    private String message;

    private LocalDateTime timestamp;
}
