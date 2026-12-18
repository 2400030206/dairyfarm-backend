package com.dairyfarm.dto.response;

import lombok.*;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReviewResponse {
    private Long reviewId;

    private Long productId;

    private String fullName;

    private int rating;

    private String comment;

    private Instant createdAt;
}
