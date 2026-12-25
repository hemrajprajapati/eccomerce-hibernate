package com.ecommerce.controller;

import com.ecommerce.service.CartException;
import com.ecommerce.service.CartOwner;
import com.ecommerce.service.CartSummary;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * /cart for logged-in users AND anonymous visitors.
 * GET shows the cart; POST action=add | update | remove, then redirects (Post-Redirect-Get).
 */
@WebServlet("/cart")
public class CartServlet extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(CartServlet.class.getName());

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        CartOwner owner = CartSupport.owner(req, resp, false);
        CartSummary summary = owner == null ? CartSummary.of(java.util.List.of()) : CartSupport.CART.getSummary(owner);
        req.setAttribute("summary", summary);
        req.getSession().setAttribute(CartSupport.COUNT_ATTR, summary.getItemCount());
        req.getRequestDispatcher("/WEB-INF/views/cart.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String action = req.getParameter("action");
        Long productId = parseLong(req.getParameter("productId"));
        CartOwner owner = CartSupport.owner(req, resp, "add".equals(action)); // only "add" may start a guest cart
        String target = "/cart";
        try {
            if (productId != null && owner != null) {
                switch (action == null ? "" : action) {
                    case "add" -> {
                        CartSupport.CART.addItem(owner, productId, parseInt(req.getParameter("quantity"), 1));
                        flash(req, "flash", "Added to your cart.");
                        if ("products".equals(req.getParameter("returnTo"))) {
                            target = "/#product-" + productId; // keep shopping on the product list
                        }
                    }
                    case "update" -> CartSupport.CART.changeQuantity(owner, productId,
                            "dec".equals(req.getParameter("op")) ? -1 : 1);
                    case "remove" -> {
                        CartSupport.CART.removeItem(owner, productId);
                        flash(req, "flash", "Item removed from your cart.");
                    }
                    default -> { }
                }
            }
        } catch (CartException e) {
            flash(req, "flashError", e.getMessage());
            if ("products".equals(req.getParameter("returnTo")) && productId != null) {
                target = "/#product-" + productId;
            }
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Cart action failed", e);
            flash(req, "flashError", "Your cart could not be updated. Please try again.");
        }
        CartSupport.refreshCount(req, owner);
        resp.sendRedirect(req.getContextPath() + target);
    }

    private static void flash(HttpServletRequest req, String kind, String msg) {
        req.getSession().setAttribute(kind, msg);
    }

    private static Long parseLong(String v) {
        try {
            return v == null ? null : Long.parseLong(v);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int parseInt(String v, int fallback) {
        try {
            return v == null ? fallback : Integer.parseInt(v);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
