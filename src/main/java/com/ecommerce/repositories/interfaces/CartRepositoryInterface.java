package com.ecommerce.repositories.interfaces;

import java.util.List;
import java.util.Optional;

import com.ecommerce.dto.order.CartItemResponseDto;
import com.ecommerce.models.order.Cart;
import com.ecommerce.models.order.CartOwner;

/** Stored carts, looked up by {@link CartOwner} (user or guest). */
public interface CartRepositoryInterface {

    /** The lines of the owner's cart, for display. Empty if there is no cart. */
    List<CartItemResponseDto> findItems(CartOwner owner);

    /** The owner's cart with its lines and products, for changing it. Call inside a transaction. */
    Optional<Cart> find(CartOwner owner);

    /** Saves a new, empty cart for the owner, who must not have one yet. Call inside a transaction. */
    Cart create(CartOwner owner);

    /** Total units in the owner's cart. */
    int countUnits(CartOwner owner);

    /** Call inside the transaction that loaded the cart. */
    void delete(Cart cart);
}
