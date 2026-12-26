package com.ecommerce.controllers.payment;

import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.http.HttpServletRequest;

import com.ecommerce.controllers.order.CartSupport;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.services.OrderService;
import com.ecommerce.services.OrderNotifier;
import com.ecommerce.util.RazorpayClient;

/**
 * Records successful Razorpay payments from any of the three places we learn about them, and sends
 * the receipt emails exactly once:
 * <ol>
 *   <li>the customer's browser returning from Razorpay Checkout (PaymentController);</li>
 *   <li>Razorpay's server-to-server webhook (RazorpayWebhookController), even if the browser was closed;</li>
 *   <li>asking Razorpay when a pending online order is viewed ({@link #reconcile}), for setups that
 *       can't receive webhooks, such as localhost.</li>
 * </ol>
 */
public final class OnlinePayments {

    private static final Logger LOG = Logger.getLogger(OnlinePayments.class.getName());
    private static final OrderService ORDERS = new OrderService();
    private static final OrderNotifier NOTIFIER = new OrderNotifier();

    private OnlinePayments() {
    }

    static OrderService.PaymentResult record(HttpServletRequest request, String razorpayOrderId, String paymentId,
                                         Long userId, Long amountPaise, String source) {
        OrderService.PaymentResult _paymentResult = ORDERS.recordOnlinePayment(razorpayOrderId, paymentId, userId, amountPaise);
        switch (_paymentResult.outcome()) {
            case RECORDED -> {
                LOG.info("Payment " + paymentId + " recorded for order " + _paymentResult.orderId() + " (via " + source + ")");
                NOTIFIER.notify(_paymentResult.orderId(), OrderNotifier.Event.ONLINE_PAYMENT_SUCCESS, CartSupport.baseUrl(request));
            }
            case RECORDED_NEEDS_REFUND -> LOG.warning("Payment " + paymentId + " received for CANCELLED order "
                    + _paymentResult.orderId() + " (via " + source + "). Refund it from the Razorpay dashboard.");
            case AMOUNT_MISMATCH -> LOG.severe("Payment " + paymentId + " for order " + _paymentResult.orderId()
                    + " has amount " + amountPaise + " paise, which does not match the order total. Not recorded (via "
                    + source + "); check it in the Razorpay dashboard.");
            case ALREADY_PAID, NOT_FOUND -> {
                // duplicate notification, or a payment for another system / unknown order: nothing to do
            }
        }
        return _paymentResult;
    }

    /**
     * If this online order is still unpaid, asks Razorpay whether it was in fact paid, and records it.
     * Returns true if the order is now paid. Never throws: a failed check just leaves the order as it was.
     */
    public static boolean reconcile(HttpServletRequest request, OrderResponseDto order) {
        if (!order.isAwaitingOnlinePayment() || order.getRazorpayOrderId() == null || !RazorpayClient.isConfigured()) {
            return false;
        }
        try {
            RazorpayClient.CapturedPayment _capturedPayment = RazorpayClient.findCapturedPayment(order.getRazorpayOrderId());
            if (_capturedPayment == null) {
                return false;
            }
            OrderService.PaymentOutcome outcome = record(request, order.getRazorpayOrderId(), _capturedPayment.paymentId(), null,
                    _capturedPayment.amountPaise(), "status check").outcome();
            return outcome == OrderService.PaymentOutcome.RECORDED || outcome == OrderService.PaymentOutcome.ALREADY_PAID;
        } catch (RazorpayClient.PaymentException _exception) {
            LOG.log(Level.FINE, "Razorpay status check failed for order " + order.getId(), _exception);
            return false;
        } catch (RuntimeException _exception) { // e.g. paid, but the database could not record it
            LOG.log(Level.WARNING, "Could not check or record the payment of order " + order.getId(), _exception);
            return false;
        }
    }
}
