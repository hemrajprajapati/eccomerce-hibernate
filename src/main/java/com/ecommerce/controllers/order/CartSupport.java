package com.ecommerce.controllers.order;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.models.order.CartOwner;
import com.ecommerce.services.CartService;
import com.ecommerce.services.serviceInterfaces.CartServiceInterface;
import com.ecommerce.util.CartCookie;

/** Works out whose cart a request uses and keeps the header badge count ("cartCount") current. */
public final class CartSupport {

    static final String COUNT_ATTR = "cartCount";
    public static final CartServiceInterface CART = new CartService();

    private CartSupport() {
    }

    /**
     * Logged-in user → their cart. Anonymous visitor → the cart named by the cart_token cookie;
     * with createGuest, a cookie is issued if there is none (otherwise null is returned).
     */
    static CartOwner owner(HttpServletRequest request, HttpServletResponse response, boolean createGuest) {
        UserResponseDto _user = currentUser(request);
        if (_user != null) {
            return CartOwner.user(_user.getId());
        }
        String token;
        if (createGuest) {
            token = CartCookie.readOrCreate(request, response);
        } else {
            token = CartCookie.read(request);
        }
        if (token == null) {
            return null;
        } else {
            return CartOwner.guest(token);
        }
    }

    /** The site's address for links in emails: APP_BASE_URL if set, else built from the request. */
    public static String baseUrl(HttpServletRequest request) {
        return com.ecommerce.util.OAuthSettings.redirectUri("APP_BASE_URL", "", request);
    }

    public static UserResponseDto currentUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        } else {
            return (UserResponseDto) session.getAttribute("user");
        }
    }

    /** Recounts the cart and stores it in the session for the header badge. */
    public static void refreshCount(HttpServletRequest request, CartOwner owner) {
        int count;
        if (owner == null) {
            count = 0;
        } else {
            count = CART.countItems(owner);
        }
        request.getSession().setAttribute(COUNT_ATTR, count);
    }
}
