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
@RequestMapping("/api/cart")
@Tag(name = "Cart APIs")
public class CartController {
    @Autowired private CartService cartService;

    @Operation(summary = "Add units of a product")
    @PostMapping("/add")
    public ResponseEntity<CartResponse> addToCart(@Valid @RequestBody CartRequest request) {
        return ResponseEntity.ok(cartService.addToCart(request));
    }

    @Operation(summary = "View current prices and total")
    @GetMapping
    public ResponseEntity<CartResponse> getCartItems() {
        return ResponseEntity.ok(cartService.getCartItems());
    }

    @Operation(summary = "Set an item quantity")
    @PutMapping("/{itemId}")
    public ResponseEntity<CartResponse> updateCartQuantity(
            @PathVariable Long itemId, @Valid @RequestBody QuantityRequest request) {
        return ResponseEntity.ok(cartService.updateCartQuantity(itemId, request));
    }

    @Operation(summary = "Remove a cart item")
    @DeleteMapping("/{itemId}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> removeCartItem(@PathVariable Long itemId) {
        cartService.removeCartItem(itemId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Clear my cart")
    @DeleteMapping("/clear")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> clearCart() {
        cartService.clearCart();
        return ResponseEntity.noContent().build();
    }
}
