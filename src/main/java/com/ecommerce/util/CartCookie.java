package com.ecommerce.util;

import java.security.SecureRandom;
import java.util.Base64;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** The anonymous visitor's cart token, kept in an HttpOnly "cart_token" cookie for 30 days. */
public final class CartCookie {

    public static final String NAME = "cart_token";
    private static final int MAX_AGE = 30 * 24 * 60 * 60;
    private static final SecureRandom RANDOM = new SecureRandom();

    private CartCookie() {
    }

    /** The token from the request, or null if absent or malformed. */
    public static String read(HttpServletRequest _request) {
        if (_request.getCookies() == null) return null;
        for (Cookie _cookie : _request.getCookies()) {
            if (NAME.equals(_cookie.getName()) && _cookie.getValue() != null && _cookie.getValue().matches("[A-Za-z0-9_-]{43}")) {
                return _cookie.getValue();
            }
        }
        return null;
    }

    /** Returns the existing token, or creates one and sets the cookie. */
    public static String readOrCreate(HttpServletRequest _request, HttpServletResponse _response) {
        String token = read(_request);
        if (token == null) {
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            write(_request, _response, token, MAX_AGE);
        }
        return token;
    }

    public static void clear(HttpServletRequest _request, HttpServletResponse _response) {
        write(_request, _response, "", 0);
    }

    private static void write(HttpServletRequest _request, HttpServletResponse _response, String value, int maxAge) {
        String path = _request.getContextPath().isEmpty() ? "/" : _request.getContextPath();
        _response.addHeader("Set-Cookie", NAME + "=" + value + "; Path=" + path + "; Max-Age=" + maxAge
                + "; HttpOnly; SameSite=Lax" + (_request.isSecure() ? "; Secure" : ""));
    }
}
