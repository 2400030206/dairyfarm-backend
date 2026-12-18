package com.dairyfarm.service;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;

public interface ReviewService {
    ReviewResponse addReview(ReviewRequest request);

    RatingsResponse getProductReviews(Long productId, int page, int size);

    ReviewResponse updateReview(Long id, EditReviewRequest request);

    void deleteReview(Long id);
}
