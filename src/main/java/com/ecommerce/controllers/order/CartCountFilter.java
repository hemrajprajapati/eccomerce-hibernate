package com.ecommerce.controllers.order;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import com.ecommerce.models.order.CartOwner;

/**
 * Makes ${cartCount} available to every page for the header cart badge.
 * The count is cached in the session and recomputed only when missing (e.g. a returning
 * guest's first request); cart actions refresh it themselves.
 */
@WebFilter("/*")
public class CartCountFilter extends HttpFilter {

    private static final Logger LOG = Logger.getLogger(CartCountFilter.class.getName());

    @Override
    protected void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        String path = request.getServletPath();
        if (!path.startsWith("/css/") && !path.startsWith("/js/")) {
            HttpSession session = request.getSession(false);
            Object cached;
            if (session == null) {
                cached = null;
            } else {
                cached = session.getAttribute(CartSupport.COUNT_ATTR);
            }
            if (cached == null) {
                CartOwner owner = CartSupport.owner(request, response, false);
                if (owner != null) {
                    try {
                        CartSupport.refreshCount(request, owner);
                    } catch (RuntimeException _exception) {
                        LOG.log(Level.FINE, "Cart count unavailable", _exception);
                    }
                }
            }
        }
        chain.doFilter(request, response);
    }
}
