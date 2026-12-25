package com.ecommerce.controller;

import com.ecommerce.model.User;
import com.ecommerce.service.CartOwner;
import com.ecommerce.service.CartService;
import com.ecommerce.util.CartCookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/** Works out whose cart a request uses and keeps the header badge count ("cartCount") current. */
final class CartSupport {

    static final String COUNT_ATTR = "cartCount";
    static final CartService CART = new CartService();

    private CartSupport() {
    }

    /**
     * Logged-in user → their cart. Anonymous visitor → the cart named by the cart_token cookie;
     * with createGuest, a cookie is issued if there is none (otherwise null is returned).
     */
    static CartOwner owner(HttpServletRequest req, HttpServletResponse resp, boolean createGuest) {
        User user = currentUser(req);
        if (user != null) return CartOwner.user(user.getId());
        String token = createGuest ? CartCookie.readOrCreate(req, resp) : CartCookie.read(req);
        return token == null ? null : CartOwner.guest(token);
    }

    /** The site's address for links in emails: APP_BASE_URL if set, else built from the request. */
    static String baseUrl(HttpServletRequest req) {
        return com.ecommerce.util.OAuthSettings.redirectUri("APP_BASE_URL", "", req);
    }

    static User currentUser(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        return session == null ? null : (User) session.getAttribute("user");
    }

    /** Recounts the cart and stores it in the session for the header badge. */
    static void refreshCount(HttpServletRequest req, CartOwner owner) {
        int count = owner == null ? 0 : CART.countItems(owner);
        req.getSession().setAttribute(COUNT_ATTR, count);
    }
}
