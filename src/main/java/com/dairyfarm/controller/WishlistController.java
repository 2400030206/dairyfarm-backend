package com.dairyfarm.controller;

import com.dairyfarm.dto.response.*;
import com.dairyfarm.service.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/wishlist")
@Tag(name = "Wishlist APIs")
public class WishlistController {
    @Autowired private WishlistService wishlistService;

    @Operation(summary = "View favourites")
    @GetMapping
    public ResponseEntity<List<ProductResponse>> getWishlist() {
        return ResponseEntity.ok(wishlistService.getWishlist());
    }

    @Operation(summary = "Save a product")
    @PostMapping("/{productId}")
    public ResponseEntity<ProductResponse> addFavourite(@PathVariable Long productId) {
        return ResponseEntity.ok(wishlistService.addFavourite(productId));
    }

    @Operation(summary = "Remove a favourite")
    @DeleteMapping("/{productId}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> removeFavourite(@PathVariable Long productId) {
        wishlistService.removeFavourite(productId);
        return ResponseEntity.noContent().build();
    }
}
