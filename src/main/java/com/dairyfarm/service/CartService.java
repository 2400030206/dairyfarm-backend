package com.dairyfarm.service;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;

import java.math.BigDecimal;
import java.util.List;

public interface CartService {
    CartResponse addToCart(CartRequest request);

    CartResponse getCartItems();

    BigDecimal calculateCartTotal(List<CartItemResponse> lines);

    CartResponse updateCartQuantity(Long itemId, QuantityRequest request);

    void removeCartItem(Long itemId);

    void clearCart();
}
