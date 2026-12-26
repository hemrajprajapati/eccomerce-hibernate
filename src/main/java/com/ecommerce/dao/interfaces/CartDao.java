package com.ecommerce.dao.interfaces;

import com.ecommerce.models.order.Cart;

/** Queries on the carts and cart_items tables. */
public interface CartDao {

    /** The user's cart with its lines and products, or null. */
    Cart findByUserId(long userId);

    /** The anonymous visitor's cart with its lines and products, or null. */
    Cart findByGuestToken(String token);

    long countUnitsByUserId(long userId);

    long countUnitsByGuestToken(String token);

    void save(Cart cart);

    void delete(Cart cart);
}
