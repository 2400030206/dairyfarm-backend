package com.dairyfarm.serviceimpl;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.exception.ResourceNotFoundException;
import com.dairyfarm.repository.*;
import com.dairyfarm.security.CurrentUser;
import com.dairyfarm.service.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class CartServiceImpl implements CartService {
    @Autowired private CartRepository carts;

    @Autowired private CartItemRepository items;

    @Autowired private CurrentUser current;

    @Autowired private Inventory inventory;

    @Autowired private Clock clock;

    private Cart cart() {
        User user = current.lock();
        return carts.findByUserUserId(user.getUserId())
                .orElseGet(() -> carts.save(new Cart(null, user)));
    }

    @Override
    public CartResponse addToCart(CartRequest request) {
        Cart cart = cart();
        Product product = inventory.lock(request.getProductId());
        CartItem item =
                items.findByCartAndProductProductId(cart, product.getProductId())
                        .orElse(new CartItem(null, cart, product, 0));
        int quantity = item.getQuantity() + request.getQuantity();
        if (quantity > 10000) throw new ApiException("Cart item limit is 10000");
        inventory.check(product, quantity, LocalDate.now(clock));
        item.setQuantity(quantity);
        items.save(item);
        return view(cart);
    }

    @Override
    public CartResponse getCartItems() {
        return view(cart());
    }

    private CartResponse view(Cart cart) {
        List<CartItemResponse> result = new ArrayList<>();
        for (CartItem item : items.findByCartOrderByProductProductIdAsc(cart)) {
            Product p = item.getProduct();
            BigDecimal subtotal = p.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
            result.add(
                    new CartItemResponse(
                            item.getCartItemId(),
                            p.getProductId(),
                            p.getProductName(),
                            item.getQuantity(),
                            p.getPrice(),
                            subtotal,
                            p.isAvailable() && inventory.count(p) >= item.getQuantity()));
        }
        return new CartResponse(result, calculateCartTotal(result));
    }

    @Override
    public BigDecimal calculateCartTotal(List<CartItemResponse> lines) {
        BigDecimal total = BigDecimal.ZERO;
        for (CartItemResponse line : lines) total = total.add(line.getSubtotal());
        return total;
    }

    private CartItem owned(Cart cart, Long id) {
        return items.findByCartAndCartItemId(cart, id)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item"));
    }

    @Override
    public CartResponse updateCartQuantity(Long itemId, QuantityRequest request) {
        Cart cart = cart();
        CartItem item = owned(cart, itemId);
        Product product = inventory.lock(item.getProduct().getProductId());
        inventory.check(product, request.getQuantity(), LocalDate.now(clock));
        item.setQuantity(request.getQuantity());
        return view(cart);
    }

    @Override
    public void removeCartItem(Long itemId) {
        items.delete(owned(cart(), itemId));
    }

    @Override
    public void clearCart() {
        items.deleteByCart(cart());
    }
}
