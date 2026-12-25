package com.ecommerce.controller;

import com.ecommerce.service.CartOwner;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Makes ${cartCount} available to every page for the header cart badge.
 * The count is cached in the session and recomputed only when missing (e.g. a returning
 * guest's first request); cart actions refresh it themselves.
 */
@WebFilter("/*")
public class CartCountFilter extends HttpFilter {

    private static final Logger LOG = Logger.getLogger(CartCountFilter.class.getName());

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        String path = req.getServletPath();
        if (!path.startsWith("/css/") && !path.startsWith("/js/")) {
            HttpSession session = req.getSession(false);
            Object cached = session == null ? null : session.getAttribute(CartSupport.COUNT_ATTR);
            if (cached == null) {
                CartOwner owner = CartSupport.owner(req, resp, false);
                if (owner != null) {
                    try {
                        CartSupport.refreshCount(req, owner);
                    } catch (RuntimeException e) {
                        LOG.log(Level.FINE, "Cart count unavailable", e);
                    }
                }
            }
        }
        chain.doFilter(req, resp);
    }
}
