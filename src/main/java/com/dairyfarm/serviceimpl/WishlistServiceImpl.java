package com.dairyfarm.serviceimpl;

import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.exception.ResourceNotFoundException;
import com.dairyfarm.repository.*;
import com.dairyfarm.security.CurrentUser;
import com.dairyfarm.service.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class WishlistServiceImpl implements WishlistService {
    @Autowired private WishlistRepository favourites;

    @Autowired private ProductService catalog;

    @Autowired private ProductRepository products;

    @Autowired private CurrentUser current;

    @Override
    public ProductResponse addFavourite(Long productId) {
        User user = current.lock();
        ProductResponse product = catalog.getProductById(productId);
        if (favourites.findByUserUserIdAndProductProductId(current.id(), productId).isEmpty()) {
            favourites.save(new Wishlist(null, user, products.getReferenceById(productId)));
        }
        return product;
    }

    @Override
    public void removeFavourite(Long productId) {
        current.lock();
        Wishlist item =
                favourites
                        .findByUserUserIdAndProductProductId(current.id(), productId)
                        .orElseThrow(() -> new ResourceNotFoundException("Favourite"));
        favourites.delete(item);
    }

    @Override
    public List<ProductResponse> getWishlist() {
        List<ProductResponse> result = new ArrayList<>();
        for (Wishlist item : favourites.findByUserUserId(current.id()))
            result.add(catalog.getProductById(item.getProduct().getProductId()));
        return result;
    }
}
