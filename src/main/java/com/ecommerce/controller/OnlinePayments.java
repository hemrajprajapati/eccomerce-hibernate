package com.ecommerce.controller;

import com.ecommerce.dao.OrderDao;
import com.ecommerce.model.CustomerOrder;
import com.ecommerce.service.OrderNotifier;
import com.ecommerce.util.RazorpayClient;
import jakarta.servlet.http.HttpServletRequest;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Records successful Razorpay payments from any of the three places we learn about them, and sends
 * the receipt emails exactly once:
 * <ol>
 *   <li>the customer's browser returning from Razorpay Checkout (PaymentServlet);</li>
 *   <li>Razorpay's server-to-server webhook (RazorpayWebhookServlet), even if the browser was closed;</li>
 *   <li>asking Razorpay when a pending online order is viewed ({@link #reconcile}), for setups that
 *       can't receive webhooks, such as localhost.</li>
 * </ol>
 */
final class OnlinePayments {

    private static final Logger LOG = Logger.getLogger(OnlinePayments.class.getName());
    private static final OrderDao ORDERS = new OrderDao();
    private static final OrderNotifier NOTIFIER = new OrderNotifier();

    private OnlinePayments() {
    }

    static OrderDao.PaymentResult record(HttpServletRequest req, String razorpayOrderId, String paymentId,
                                         Long userId, Long amountPaise, String source) {
        OrderDao.PaymentResult r = ORDERS.recordOnlinePayment(razorpayOrderId, paymentId, userId, amountPaise);
        switch (r.outcome()) {
            case RECORDED -> {
                LOG.info("Payment " + paymentId + " recorded for order " + r.orderId() + " (via " + source + ")");
                NOTIFIER.notify(r.orderId(), OrderNotifier.Event.ONLINE_PAYMENT_SUCCESS, CartSupport.baseUrl(req));
            }
            case RECORDED_NEEDS_REFUND -> LOG.warning("Payment " + paymentId + " received for CANCELLED order "
                    + r.orderId() + " (via " + source + "). Refund it from the Razorpay dashboard.");
            case AMOUNT_MISMATCH -> LOG.severe("Payment " + paymentId + " for order " + r.orderId()
                    + " has amount " + amountPaise + " paise, which does not match the order total. Not recorded (via "
                    + source + "); check it in the Razorpay dashboard.");
            case ALREADY_PAID, NOT_FOUND -> {
                // duplicate notification, or a payment for another system / unknown order: nothing to do
            }
        }
        return r;
    }

    /**
     * If this online order is still unpaid, asks Razorpay whether it was in fact paid, and records it.
     * Returns true if the order is now paid. Never throws: a failed check just leaves the order as it was.
     */
    static boolean reconcile(HttpServletRequest req, CustomerOrder order) {
        if (!order.isAwaitingOnlinePayment() || order.getRazorpayOrderId() == null || !RazorpayClient.isConfigured()) {
            return false;
        }
        try {
            RazorpayClient.CapturedPayment p = RazorpayClient.findCapturedPayment(order.getRazorpayOrderId());
            if (p == null) return false;
            OrderDao.PaymentOutcome outcome = record(req, order.getRazorpayOrderId(), p.paymentId(), null,
                    p.amountPaise(), "status check").outcome();
            return outcome == OrderDao.PaymentOutcome.RECORDED || outcome == OrderDao.PaymentOutcome.ALREADY_PAID;
        } catch (RazorpayClient.PaymentException | RuntimeException e) {
            LOG.log(Level.FINE, "Razorpay status check failed for order " + order.getId(), e);
            return false;
        }
    }
}
