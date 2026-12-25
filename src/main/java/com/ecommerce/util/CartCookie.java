package com.ecommerce.util;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.security.SecureRandom;
import java.util.Base64;

/** The anonymous visitor's cart token, kept in an HttpOnly "cart_token" cookie for 30 days. */
public final class CartCookie {

    public static final String NAME = "cart_token";
    private static final int MAX_AGE = 30 * 24 * 60 * 60;
    private static final SecureRandom RANDOM = new SecureRandom();

    private CartCookie() {
    }

    /** The token from the request, or null if absent or malformed. */
    public static String read(HttpServletRequest req) {
        if (req.getCookies() == null) return null;
        for (Cookie c : req.getCookies()) {
            if (NAME.equals(c.getName()) && c.getValue() != null && c.getValue().matches("[A-Za-z0-9_-]{43}")) {
                return c.getValue();
            }
        }
        return null;
    }

    /** Returns the existing token, or creates one and sets the cookie. */
    public static String readOrCreate(HttpServletRequest req, HttpServletResponse resp) {
        String token = read(req);
        if (token == null) {
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            write(req, resp, token, MAX_AGE);
        }
        return token;
    }

    public static void clear(HttpServletRequest req, HttpServletResponse resp) {
        write(req, resp, "", 0);
    }

    private static void write(HttpServletRequest req, HttpServletResponse resp, String value, int maxAge) {
        String path = req.getContextPath().isEmpty() ? "/" : req.getContextPath();
        resp.addHeader("Set-Cookie", NAME + "=" + value + "; Path=" + path + "; Max-Age=" + maxAge
                + "; HttpOnly; SameSite=Lax" + (req.isSecure() ? "; Secure" : ""));
    }
}
