package com.ecommerce.controller;

import com.ecommerce.dao.OrderDao;
import com.ecommerce.model.DeliveryAddress;
import com.ecommerce.model.PaymentMethod;
import com.ecommerce.model.User;
import com.ecommerce.service.CartException;
import com.ecommerce.service.CartOwner;
import com.ecommerce.service.CartSummary;
import com.ecommerce.service.OrderNotifier;
import com.ecommerce.util.RazorpayClient;
import com.ecommerce.util.SmsService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * /checkout-summary: login required (a guest is sent to /login and brought back here afterwards,
 * with their cart merged into their account).
 * GET: validates the cart and shows the Order Summary with the delivery address (name, mobile, email,
 *   address) and payment method form. The mobile number is verified by OTP on the page (OtpServlet).
 * POST: validates the address, the OTP-verified mobile and the payment method, places the order, then
 *   - Cash on Delivery: emails the receipt and redirects to the confirmation page;
 *   - Pay Online: redirects to /payment, which opens Razorpay Checkout.
 */
@WebServlet("/checkout-summary")
public class CheckoutSummaryServlet extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(CheckoutSummaryServlet.class.getName());
    private final OrderDao orderDao = new OrderDao();
    private final OrderNotifier notifier = new OrderNotifier();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = requireLogin(req, resp);
        if (user == null) return;

        CartSummary summary = CartSupport.CART.getSummary(CartOwner.user(user.getId()));
        if (summary.isEmpty()) {
            req.getSession().setAttribute("flashError", "Your cart is empty. Add some products first.");
            resp.sendRedirect(req.getContextPath() + "/cart");
            return;
        }
        if (!summary.getUnavailableLines().isEmpty()) {
            String which = summary.getUnavailableLines().stream()
                    .map(l -> l.getStockQuantity() == 0 ? l.getName() + " is out of stock"
                            : "only " + l.getStockQuantity() + " of " + l.getName() + " left")
                    .collect(Collectors.joining("; "));
            req.getSession().setAttribute("flashError", "Please update your cart: " + which + ".");
            resp.sendRedirect(req.getContextPath() + "/cart");
            return;
        }
        DeliveryAddress last = orderDao.findLastAddress(user.getId())
                .orElseGet(() -> new DeliveryAddress(user.getFullName(), "", user.getEmail(), "", "", ""));
        req.setAttribute("shipName", last.getFullName());
        req.setAttribute("shipPhone", last.getPhone());
        req.setAttribute("shipEmail", last.getEmail() == null || last.getEmail().isBlank() ? user.getEmail() : last.getEmail());
        req.setAttribute("shipAddress", last.getAddressLine());
        req.setAttribute("shipCity", last.getCity());
        req.setAttribute("shipPincode", last.getPincode());
        render(req, resp, summary, null, Map.of());
    }

    private static void render(HttpServletRequest req, HttpServletResponse resp, CartSummary summary,
                               String paymentMethod, Map<String, String> errors) throws ServletException, IOException {
        boolean onlineAvailable = RazorpayClient.isConfigured();
        if (paymentMethod == null) {
            paymentMethod = summary.isCodAvailable() || !onlineAvailable ? "COD" : "ONLINE";
        }
        req.setAttribute("summary", summary);
        req.setAttribute("onlineAvailable", onlineAvailable);
        req.setAttribute("paymentMethod", paymentMethod);
        req.setAttribute("errors", errors);
        User user = CartSupport.currentUser(req);
        req.setAttribute("verifiedPhone", user == null ? null : user.getVerifiedPhone());
        req.setAttribute("otpDevMode", SmsService.isDevMode());
        req.getRequestDispatcher("/WEB-INF/views/order-summary.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = requireLogin(req, resp);
        if (user == null) return;

        DeliveryAddress address = new DeliveryAddress(req.getParameter("shipName"), req.getParameter("shipPhone"),
                req.getParameter("shipEmail"), req.getParameter("shipAddress"), req.getParameter("shipCity"), req.getParameter("shipPincode"));
        String methodParam = req.getParameter("paymentMethod");
        PaymentMethod method = PaymentMethod.parse(methodParam);

        Map<String, String> errors = new java.util.LinkedHashMap<>(address.validate());
        // The mobile number must have been verified by OTP (now, or on an earlier order).
        if (!errors.containsKey("shipPhone") && !address.getPhone().equals(user.getVerifiedPhone())) {
            errors.put("shipPhone", "Please verify this mobile number with the OTP before placing the order.");
        }
        CartSummary summary = CartSupport.CART.getSummary(CartOwner.user(user.getId()));
        if (method == null) {
            errors.put("paymentMethod", "Choose a payment method.");
        } else if (method == PaymentMethod.ONLINE && !RazorpayClient.isConfigured()) {
            errors.put("paymentMethod", "Online payment is not available right now. Please choose Cash on Delivery.");
        } else if (method == PaymentMethod.COD && !summary.isCodAvailable()) {
            errors.put("paymentMethod", "Cash on Delivery is not available for this order amount. Please pay online.");
        }
        if (!errors.isEmpty()) {
            if (summary.isEmpty()) {
                resp.sendRedirect(req.getContextPath() + "/cart");
                return;
            }
            // Show the form again with what the user typed and the problems.
            req.setAttribute("shipName", address.getFullName());
            req.setAttribute("shipPhone", address.getPhone());
            req.setAttribute("shipEmail", req.getParameter("shipEmail"));
            req.setAttribute("shipAddress", address.getAddressLine());
            req.setAttribute("shipCity", address.getCity());
            req.setAttribute("shipPincode", address.getPincode());
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            render(req, resp, summary, methodParam, errors);
            return;
        }

        try {
            long orderId = CartSupport.CART.placeOrder(user.getId(), method, address);
            CartSupport.refreshCount(req, CartOwner.user(user.getId()));
            if (method == PaymentMethod.COD) {
                notifier.notify(orderId, OrderNotifier.Event.COD_ORDER_PLACED, CartSupport.baseUrl(req));
            }
            String next = method == PaymentMethod.ONLINE ? "/payment?id=" : "/order-confirmation?id=";
            resp.sendRedirect(req.getContextPath() + next + orderId);
        } catch (CartException e) {
            req.getSession().setAttribute("flashError", e.getMessage());
            resp.sendRedirect(req.getContextPath() + "/cart");
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Placing order failed", e);
            req.getSession().setAttribute("flashError", "Your order could not be placed. Please try again.");
            resp.sendRedirect(req.getContextPath() + "/cart");
        }
    }

    /** The logged-in user, or null after redirecting a guest to /login (returning here afterwards). */
    private static User requireLogin(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User user = CartSupport.currentUser(req);
        if (user == null) {
            req.getSession().setAttribute(LoginServlet.AFTER_LOGIN, "/checkout-summary");
            req.getSession().setAttribute("flash", "Please log in or create an account to place your order. Your cart is saved.");
            resp.sendRedirect(req.getContextPath() + "/login");
        }
        return user;
    }
}
