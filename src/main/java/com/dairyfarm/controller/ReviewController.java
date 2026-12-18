package com.dairyfarm.controller;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.service.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reviews")
@Tag(name = "Review APIs")
public class ReviewController {
    @Autowired private ReviewService reviewService;

    @Operation(summary = "Review a delivered purchase")
    @PostMapping
    public ResponseEntity<ReviewResponse> addReview(@Valid @RequestBody ReviewRequest request) {
        return ResponseEntity.ok(reviewService.addReview(request));
    }

    @Operation(summary = "View reviews and average rating")
    @GetMapping("/product/{productId}")
    public ResponseEntity<RatingsResponse> getProductReviews(
            @PathVariable Long productId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(reviewService.getProductReviews(productId, page, size));
    }

    @Operation(summary = "Update my review")
    @PutMapping("/{id}")
    public ResponseEntity<ReviewResponse> updateReview(
            @PathVariable Long id, @Valid @RequestBody EditReviewRequest request) {
        return ResponseEntity.ok(reviewService.updateReview(id, request));
    }

    @Operation(summary = "Delete my review")
    @DeleteMapping("/{id}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> deleteReview(@PathVariable Long id) {
        reviewService.deleteReview(id);
        return ResponseEntity.noContent().build();
    }
}
