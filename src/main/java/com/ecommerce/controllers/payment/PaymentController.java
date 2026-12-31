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
import com.ecommerce.services.PaymentService;
import com.ecommerce.services.ValidationException;
import com.ecommerce.services.serviceInterfaces.OrderServiceInterface;
import com.ecommerce.services.serviceInterfaces.PaymentServiceInterface;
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
    private final OrderServiceInterface orderService = new OrderService();
    private final PaymentServiceInterface paymentService = new PaymentService();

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
        if (paymentService.reconcile(order, CartSupport.baseUrl(request))) {
            Responses.done(request, response, "Good news: we have received your payment for this order.", confirmation(order));
            return;
        }

        PaymentServiceInterface.PaymentStart _paymentStart = paymentService.start(order);
        Map<String, Object> payment = new LinkedHashMap<>();
        payment.put("order", order);
        payment.put("razorpayOrderId", _paymentStart.razorpayOrderId());
        payment.put("razorpayKeyId", RazorpayClient.keyId()); // the public key; the secret stays on the server
        payment.put("razorpayTestMode", RazorpayClient.isTestMode());
        payment.put("codAvailable", orderService.isCodAllowed(order));
        payment.put("paymentError", _paymentStart.error());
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
        switch (paymentService.switchToCashOnDelivery(order, _user.getId(), CartSupport.baseUrl(request))) {
            case ALREADY_PAID -> Responses.done(request, response,
                    "We have already received your online payment for this order.", confirmation(order));
            case NOT_ALLOWED -> Responses.failed(request, response, HttpServletResponse.SC_CONFLICT,
                    "Cash on Delivery is not available for this order amount.", paymentPage(order));
            case SWITCHED -> Responses.done(request, response,
                    "Done! You'll pay in cash when your order is delivered.", confirmation(order));
            case NOTHING_TO_SWITCH -> Responses.done(request, response, null, confirmation(order)); // show it as it is
        }
    }

    private void verify(HttpServletRequest request, HttpServletResponse response, OrderResponseDto order,
                        UserResponseDto _user, PaymentRequestDto _paymentRequestDto) throws IOException {
        OrderServiceInterface.PaymentResult _paymentResult;
        try {
            _paymentResult = paymentService.confirmCheckout(order, _paymentRequestDto, _user.getId(),
                    CartSupport.baseUrl(request));
        } catch (ValidationException _exception) {
            Responses.failed(request, response, HttpServletResponse.SC_BAD_REQUEST, _exception.getMessage(),
                    paymentPage(order));
            return;
        } catch (RuntimeException _exception) {
            // The money was taken. The webhook, or the next view of the order, records the payment later.
            LOG.log(Level.SEVERE, "Payment " + _paymentRequestDto.razorpayPaymentId() + " for order " + order.getId()
                    + " could not be recorded", _exception);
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
