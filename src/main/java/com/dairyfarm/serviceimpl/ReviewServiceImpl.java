package com.dairyfarm.serviceimpl;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.enums.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.exception.ResourceNotFoundException;
import com.dairyfarm.repository.*;
import com.dairyfarm.security.CurrentUser;
import com.dairyfarm.service.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
@Transactional
public class ReviewServiceImpl implements ReviewService {
    @Autowired private ReviewRepository reviews;

    @Autowired private ProductRepository products;

    @Autowired private OrderItemRepository purchases;

    @Autowired private CurrentUser current;

    @Autowired private Clock clock;

    @Override
    public ReviewResponse addReview(ReviewRequest request) {
        Long productId = request.getProductId();
        User user = current.lock();
        if (!purchases.existsByOrderUserUserIdAndProductProductIdAndOrderOrderStatus(
                current.id(), productId, OrderStatus.DELIVERED)) {
            throw new ApiException(403, "Only delivered purchases can be reviewed");
        }
        if (reviews.existsByUserUserIdAndProductProductId(current.id(), productId))
            throw new ApiException(409, "Already reviewed");
        Review review =
                new Review(
                        null,
                        user,
                        products.getReferenceById(productId),
                        request.getRating(),
                        request.getComment(),
                        clock.instant());
        return response(reviews.save(review));
    }

    @Override
    public RatingsResponse getProductReviews(Long productId, int page, int size) {
        if (!products.existsById(productId)) throw new ResourceNotFoundException("Product");
        return new RatingsResponse(
                reviews.average(productId),
                reviews.findByProductProductId(productId, Pages.of(page, size, "reviewId"))
                        .map(this::response));
    }

    @Override
    public ReviewResponse updateReview(Long id, EditReviewRequest request) {
        Review r = owned(id);
        r.setComment(request.getComment());
        r.setRating(request.getRating());
        return response(r);
    }

    @Override
    public void deleteReview(Long id) {
        reviews.delete(owned(id));
    }

    private Review owned(Long id) {
        Review review =
                reviews.findById(id).orElseThrow(() -> new ResourceNotFoundException("Review"));
        current.checkOwner(review.getUser());
        return review;
    }

    private ReviewResponse response(Review r) {
        return new ReviewResponse(
                r.getReviewId(),
                r.getProduct().getProductId(),
                r.getUser().getFullName(),
                r.getRating(),
                r.getComment(),
                r.getCreatedAt());
    }
}
