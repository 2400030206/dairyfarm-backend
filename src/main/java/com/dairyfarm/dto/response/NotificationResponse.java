package com.dairyfarm.dto.response;

import lombok.*;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificationResponse {
    private Long notificationId;

    private String message;

    private Instant createdAt;

    private boolean read;
}
