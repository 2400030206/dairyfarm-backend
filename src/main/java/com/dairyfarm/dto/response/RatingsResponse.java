package com.dairyfarm.dto.response;

import lombok.*;

import org.springframework.data.domain.Page;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RatingsResponse {
    private double averageRating;

    private Page<ReviewResponse> reviews;
}
