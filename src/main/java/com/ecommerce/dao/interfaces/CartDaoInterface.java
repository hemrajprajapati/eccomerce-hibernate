package com.ecommerce.dao.interfaces;

import java.util.List;

import com.ecommerce.dto.order.CartItemResponseDto;
import com.ecommerce.models.order.Cart;

/** Queries on the carts and cart_items tables. */
public interface CartDaoInterface {

    /** The lines of the user's cart, for display. Empty if there is no cart. */
    List<CartItemResponseDto> findItemsByUserId(long userId);

    /** The lines of the anonymous visitor's cart, for display. Empty if there is no cart. */
    List<CartItemResponseDto> findItemsByGuestToken(String token);

    /** The user's cart with its lines and products, for changing it, or null. */
    Cart findByUserId(long userId);

    /** The anonymous visitor's cart with its lines and products, for changing it, or null. */
    Cart findByGuestToken(String token);

    long countUnitsByUserId(long userId);

    long countUnitsByGuestToken(String token);

    void save(Cart cart);

    void delete(Cart cart);
}
