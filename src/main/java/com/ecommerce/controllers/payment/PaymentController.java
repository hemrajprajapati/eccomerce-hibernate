package com.ecommerce.controllers.payment;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.ecommerce.controllers.common.RequestReader;
import com.ecommerce.controllers.common.Responses;
import com.ecommerce.controllers.order.CartSupport;
import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.dto.payment.PaymentRequestDto;
import com.ecommerce.services.OrderService;
import com.ecommerce.services.OrderNotifier;
import com.ecommerce.util.RazorpayClient;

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
public class PaymentController extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(PaymentController.class.getName());
    private final OrderService orderService = new OrderService();
    private final OrderNotifier notifier = new OrderNotifier();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        UserResponseDto _user = CartSupport.currentUser(request);
        if (_user == null) {
            Responses.loginRequired(request, response, null);
            return;
        }
        PaymentRequestDto _paymentRequestDto = RequestReader.read(request, PaymentRequestDto.class);
        Optional<OrderResponseDto> found = load(_paymentRequestDto, _user);
        if (found.isEmpty()) {
            Responses.notFound(request, response);
            return;
        }
        OrderResponseDto order = found.get();
        if (!order.isAwaitingOnlinePayment()) {
            Responses.done(request, response, null, confirmation(order)); // already paid, or COD
            return;
        }
        // Paid earlier but the browser never came back? Ask Razorpay before offering to pay again.
        if (OnlinePayments.reconcile(request, order)) {
            Responses.done(request, response, "Good news: we have received your payment for this order.", confirmation(order));
            return;
        }

        String paymentError = null;
        String razorpayOrderId = order.getRazorpayOrderId();
        if (razorpayOrderId == null && RazorpayClient.isConfigured()) {
            try {
                String created = RazorpayClient.createOrder(order.getAmountInPaise(),
                        "shopease-order-" + order.getId(), order.getId());
                razorpayOrderId = orderService.attachRazorpayOrder(order.getId(), created);
            } catch (RazorpayClient.PaymentException _exception) {
                LOG.log(Level.WARNING, "Razorpay order creation failed for order " + order.getId(), _exception);
                paymentError = _exception.getMessage();
            }
        } else if (!RazorpayClient.isConfigured()) {
            paymentError = "Online payment is not available right now.";
        }

        Map<String, Object> payment = new LinkedHashMap<>();
        payment.put("order", order);
        payment.put("razorpayOrderId", razorpayOrderId);
        payment.put("razorpayKeyId", RazorpayClient.keyId()); // the public key; the secret stays on the server
        payment.put("razorpayTestMode", RazorpayClient.isTestMode());
        payment.put("codAvailable", orderService.isCodAllowed(order));
        payment.put("paymentError", paymentError);
        if (Responses.wantsJson(request)) {
            Responses.sendJson(response, HttpServletResponse.SC_OK, payment);
            return;
        }
        payment.forEach(request::setAttribute);
        request.getRequestDispatcher("/WEB-INF/views/payment.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        UserResponseDto _user = CartSupport.currentUser(request);
        if (_user == null) {
            Responses.loginRequired(request, response, null);
            return;
        }
        PaymentRequestDto _paymentRequestDto = RequestReader.read(request, PaymentRequestDto.class);
        Optional<OrderResponseDto> found = load(_paymentRequestDto, _user);
        if (found.isEmpty()) {
            Responses.notFound(request, response);
            return;
        }
        OrderResponseDto order = found.get();
        if ("cod".equals(_paymentRequestDto.action())) {
            switchToCod(request, response, order, _user);
        } else if ("verify".equals(_paymentRequestDto.action())) {
            verify(request, response, order, _user, _paymentRequestDto);
        } else {
            Responses.error(request, response, HttpServletResponse.SC_BAD_REQUEST, "Unknown action.");
        }
    }

    private void switchToCod(HttpServletRequest request, HttpServletResponse response, OrderResponseDto order,
                             UserResponseDto _user) throws IOException {
        if (OnlinePayments.reconcile(request, order)) { // paid online after all
            Responses.done(request, response, "We have already received your online payment for this order.",
                    confirmation(order));
        } else if (!orderService.isCodAllowed(order)) {
            Responses.failed(request, response, HttpServletResponse.SC_CONFLICT,
                    "Cash on Delivery is not available for this order amount.", paymentPage(order));
        } else if (orderService.switchToCashOnDelivery(order.getId(), _user.getId())) {
            notifier.notify(order.getId(), OrderNotifier.Event.COD_ORDER_PLACED, CartSupport.baseUrl(request));
            Responses.done(request, response, "Done! You'll pay in cash when your order is delivered.",
                    confirmation(order));
        } else {
            Responses.done(request, response, null, confirmation(order)); // nothing to switch: show the order as it is
        }
    }

    private void verify(HttpServletRequest request, HttpServletResponse response, OrderResponseDto order,
                        UserResponseDto _user, PaymentRequestDto _paymentRequestDto) throws IOException {
        String razorpayOrderId = _paymentRequestDto.razorpayOrderId();
        String paymentId = _paymentRequestDto.razorpayPaymentId();
        boolean ours = razorpayOrderId != null && razorpayOrderId.equals(order.getRazorpayOrderId());
        if (!ours || !RazorpayClient.verifySignature(razorpayOrderId, paymentId, _paymentRequestDto.razorpaySignature())) {
            LOG.warning("Rejected payment callback for order " + order.getId() + " (bad signature or order id)");
            Responses.failed(request, response, HttpServletResponse.SC_BAD_REQUEST,
                    "We could not verify that payment. You have not been charged twice; please try again "
                            + "or contact support if money was deducted.", paymentPage(order));
            return;
        }
        OrderService.PaymentResult _paymentResult;
        try {
            _paymentResult = OnlinePayments.record(request, razorpayOrderId, paymentId, _user.getId(), null, "checkout");
        } catch (RuntimeException _exception) {
            // The money was taken. The webhook, or the next view of the order, records the payment later.
            LOG.log(Level.SEVERE, "Payment " + paymentId + " for order " + order.getId() + " could not be recorded", _exception);
            Responses.failed(request, response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "We received your payment but could not update your order yet. Please do not pay again; "
                            + "check this order in a few minutes or contact support.", confirmation(order));
            return;
        }
        switch (_paymentResult.outcome()) {
            case RECORDED -> Responses.done(request, response,
                    "Payment successful. Thank you! A receipt has been emailed to you.", confirmation(order));
            case RECORDED_NEEDS_REFUND -> Responses.failed(request, response, HttpServletResponse.SC_CONFLICT,
                    "This order was cancelled before your payment arrived. "
                            + "Your payment will be refunded; please contact support if you have questions.",
                    confirmation(order));
            // ALREADY_PAID (double submit or webhook was first): just show the confirmation
            default -> Responses.done(request, response, null, confirmation(order));
        }
    }

    /** The order the request names, only if this user placed it. */
    private Optional<OrderResponseDto> load(PaymentRequestDto _paymentRequestDto, UserResponseDto _user) {
        Long orderId = _paymentRequestDto.requestedOrderId();
        if (orderId == null) {
            return Optional.empty();
        }
        return orderService.findForUser(orderId, _user.getId()); // other users' orders: not found
    }

    private static String confirmation(OrderResponseDto order) {
        return "/order-confirmation?id=" + order.getId();
    }

    private static String paymentPage(OrderResponseDto order) {
        return "/payment?id=" + order.getId();
    }
}
