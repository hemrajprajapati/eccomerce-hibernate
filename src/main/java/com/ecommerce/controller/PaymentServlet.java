package com.ecommerce.controller;

import com.ecommerce.dao.OrderDao;
import com.ecommerce.model.CustomerOrder;
import com.ecommerce.model.User;
import com.ecommerce.service.OrderNotifier;
import com.ecommerce.util.PricingConfig;
import com.ecommerce.util.RazorpayClient;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * /payment: online payment of a placed order with Razorpay Standard Checkout.
 *
 * <ul>
 *   <li>GET ?id=N: creates the Razorpay order (once) and shows the "Pay" page, which opens Razorpay
 *       Checkout in the browser (js/app.js).</li>
 *   <li>POST action=verify: Razorpay's success callback (razorpay_order_id, razorpay_payment_id,
 *       razorpay_signature). The signature is checked with the key secret before the order is marked paid.</li>
 *   <li>POST action=cod: pay this order by Cash on Delivery instead.</li>
 * </ul>
 * Only the customer who placed the order can use these.
 */
@WebServlet("/payment")
public class PaymentServlet extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(PaymentServlet.class.getName());
    private final OrderDao orderDao = new OrderDao();
    private final OrderNotifier notifier = new OrderNotifier();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = CartSupport.currentUser(req);
        if (user == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        Optional<CustomerOrder> found = load(req, user);
        if (found.isEmpty()) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        CustomerOrder order = found.get();
        if (!order.isAwaitingOnlinePayment()) {
            resp.sendRedirect(confirmation(req, order.getId())); // already paid, or COD
            return;
        }
        // Paid earlier but the browser never came back? Ask Razorpay before offering to pay again.
        if (OnlinePayments.reconcile(req, order)) {
            req.getSession().setAttribute("flash", "Good news: we have received your payment for this order.");
            resp.sendRedirect(confirmation(req, order.getId()));
            return;
        }

        String razorpayOrderId = order.getRazorpayOrderId();
        if (razorpayOrderId == null && RazorpayClient.isConfigured()) {
            try {
                String created = RazorpayClient.createOrder(order.getAmountInPaise(),
                        "shopease-order-" + order.getId(), order.getId());
                razorpayOrderId = orderDao.attachRazorpayOrder(order.getId(), created);
            } catch (RazorpayClient.PaymentException e) {
                LOG.log(Level.WARNING, "Razorpay order creation failed for order " + order.getId(), e);
                req.setAttribute("paymentError", e.getMessage());
            }
        } else if (!RazorpayClient.isConfigured()) {
            req.setAttribute("paymentError", "Online payment is not available right now.");
        }

        req.setAttribute("order", order);
        req.setAttribute("razorpayOrderId", razorpayOrderId);
        req.setAttribute("razorpayKeyId", RazorpayClient.keyId());
        req.setAttribute("razorpayTestMode", RazorpayClient.isTestMode());
        req.setAttribute("codAvailable", order.getTotalAmount().compareTo(PricingConfig.COD_MAX_AMOUNT) <= 0);
        req.getRequestDispatcher("/WEB-INF/views/payment.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User user = CartSupport.currentUser(req);
        if (user == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        Optional<CustomerOrder> found = load(req, user);
        if (found.isEmpty()) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        CustomerOrder order = found.get();
        String action = req.getParameter("action");

        if ("cod".equals(action)) {
            if (OnlinePayments.reconcile(req, order)) { // paid online after all
                req.getSession().setAttribute("flash", "We have already received your online payment for this order.");
                resp.sendRedirect(confirmation(req, order.getId()));
                return;
            }
            if (order.getTotalAmount().compareTo(PricingConfig.COD_MAX_AMOUNT) > 0) {
                flashError(req, "Cash on Delivery is not available for this order amount.");
                resp.sendRedirect(paymentPage(req, order.getId()));
            } else if (orderDao.switchToCashOnDelivery(order.getId(), user.getId())) {
                req.getSession().setAttribute("flash", "Done! You'll pay in cash when your order is delivered.");
                notifier.notify(order.getId(), OrderNotifier.Event.COD_ORDER_PLACED, CartSupport.baseUrl(req));
                resp.sendRedirect(confirmation(req, order.getId()));
            } else {
                resp.sendRedirect(confirmation(req, order.getId()));
            }
            return;
        }

        if ("verify".equals(action)) {
            String rzpOrderId = req.getParameter("razorpay_order_id");
            String paymentId = req.getParameter("razorpay_payment_id");
            String signature = req.getParameter("razorpay_signature");
            boolean ours = rzpOrderId != null && rzpOrderId.equals(order.getRazorpayOrderId());
            if (!ours || !RazorpayClient.verifySignature(rzpOrderId, paymentId, signature)) {
                LOG.warning("Rejected payment callback for order " + order.getId() + " (bad signature or order id)");
                flashError(req, "We could not verify that payment. You have not been charged twice; please try again "
                        + "or contact support if money was deducted.");
                resp.sendRedirect(paymentPage(req, order.getId()));
                return;
            }
            OrderDao.PaymentResult r = OnlinePayments.record(req, rzpOrderId, paymentId, user.getId(), null, "checkout");
            switch (r.outcome()) {
                case RECORDED -> req.getSession().setAttribute("flash",
                        "Payment successful. Thank you! A receipt has been emailed to you.");
                case RECORDED_NEEDS_REFUND -> flashError(req, "This order was cancelled before your payment arrived. "
                        + "Your payment will be refunded; please contact support if you have questions.");
                default -> {
                    // ALREADY_PAID (double submit or webhook was first): just show the confirmation
                }
            }
            resp.sendRedirect(confirmation(req, order.getId()));
            return;
        }

        resp.sendError(HttpServletResponse.SC_BAD_REQUEST);
    }

    private Optional<CustomerOrder> load(HttpServletRequest req, User user) {
        try {
            String id = req.getParameter("id");
            if (id == null) id = req.getParameter("orderId");
            return orderDao.findForUser(Long.parseLong(id), user.getId()); // other users' orders: not found
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private static void flashError(HttpServletRequest req, String message) {
        req.getSession().setAttribute("flashError", message);
    }

    private static String confirmation(HttpServletRequest req, long orderId) {
        return req.getContextPath() + "/order-confirmation?id=" + orderId;
    }

    private static String paymentPage(HttpServletRequest req, long orderId) {
        return req.getContextPath() + "/payment?id=" + orderId;
    }
}
