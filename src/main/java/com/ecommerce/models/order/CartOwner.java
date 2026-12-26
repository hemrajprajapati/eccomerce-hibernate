package com.ecommerce.models.order;

/**
 * Whose cart: a logged-in user (userId) or an anonymous visitor (guestToken from the cart_token cookie).
 * Exactly one is set.
 */
public record CartOwner(Long userId, String guestToken) {

    public static CartOwner user(long userId) {
        return new CartOwner(userId, null);
    }

    public static CartOwner guest(String token) {
        return new CartOwner(null, token);
    }

    public boolean isGuest() {
        return userId == null;
    }
}
