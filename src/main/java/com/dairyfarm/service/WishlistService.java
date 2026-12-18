package com.dairyfarm.service;

import com.dairyfarm.dto.response.*;

import java.util.List;

public interface WishlistService {
    ProductResponse addFavourite(Long productId);

    void removeFavourite(Long productId);

    List<ProductResponse> getWishlist();
}
