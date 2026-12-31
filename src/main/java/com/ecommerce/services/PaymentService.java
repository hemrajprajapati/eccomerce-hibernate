package com.ecommerce.services;

import java.util.logging.Level;
import java.util.logging.Logger;

import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.dto.payment.PaymentRequestDto;
import com.ecommerce.dto.payment.RazorpayWebhookRequestDto;
import com.ecommerce.services.serviceInterfaces.OrderNotifierInterface;
import com.ecommerce.services.serviceInterfaces.OrderServiceInterface;
import com.ecommerce.services.serviceInterfaces.PaymentServiceInterface;
import com.ecommerce.util.RazorpayClient;

/** {@link PaymentServiceInterface} using Razorpay. */
public class PaymentService implements PaymentServiceInterface {

    private static final Logger LOG = Logger.getLogger(PaymentService.class.getName());

    private final OrderServiceInterface orderService;
    private final OrderNotifierInterface orderNotifier;

    public PaymentService() {
        this(new OrderService(), new OrderNotifier());
    }

    public PaymentService(OrderServiceInterface orderService, OrderNotifierInterface orderNotifier) {
        this.orderService = orderService;
        this.orderNotifier = orderNotifier;
    }

    @Override
    public PaymentStart start(OrderResponseDto order) {
        if (!RazorpayClient.isConfigured()) {
            return new PaymentStart(order.getRazorpayOrderId(), "Online payment is not available right now.");
        }
        if (order.getRazorpayOrderId() != null) {
            return new PaymentStart(order.getRazorpayOrderId(), null);
        }
        try {
            String created = RazorpayClient.createOrder(order.getAmountInPaise(),
                    "shopease-order-" + order.getId(), order.getId());
            return new PaymentStart(orderService.attachRazorpayOrder(order.getId(), created), null);
        } catch (RazorpayClient.PaymentException _exception) {
            LOG.log(Level.WARNING, "Razorpay order creation failed for order " + order.getId(), _exception);
            return new PaymentStart(null, _exception.getMessage());
        }
    }

    @Override
    public OrderServiceInterface.PaymentResult confirmCheckout(OrderResponseDto order, PaymentRequestDto _paymentRequestDto,
                                                      long userId, String baseUrl) throws ValidationException {
        String razorpayOrderId = _paymentRequestDto.razorpayOrderId();
        String paymentId = _paymentRequestDto.razorpayPaymentId();
        boolean ours = razorpayOrderId != null && razorpayOrderId.equals(order.getRazorpayOrderId());
        if (!ours || !RazorpayClient.verifySignature(razorpayOrderId, paymentId, _paymentRequestDto.razorpaySignature())) {
            LOG.warning("Rejected payment callback for order " + order.getId() + " (bad signature or order id)");
            throw new ValidationException("We could not verify that payment. You have not been charged twice; "
                    + "please try again or contact support if money was deducted.");
        }
        return record(razorpayOrderId, paymentId, userId, null, "checkout", baseUrl);
    }

    @Override
    public String recordWebhook(RazorpayWebhookRequestDto _webhookRequestDto, String baseUrl) {
        if (!_webhookRequestDto.isPaymentEvent()) {
            return "ignored " + _webhookRequestDto.event(); // e.g. payment.failed: the order simply stays unpaid
        }
        if (_webhookRequestDto.orderId() == null || !"INR".equals(_webhookRequestDto.currency())) {
            return "no order id / not INR";
        }
        return record(_webhookRequestDto.orderId(), _webhookRequestDto.paymentId(), null,
                _webhookRequestDto.amountPaise(), "webhook " + _webhookRequestDto.event(), baseUrl).outcome().name();
    }

    @Override
    public boolean reconcile(OrderResponseDto order, String baseUrl) {
        if (!order.isAwaitingOnlinePayment() || order.getRazorpayOrderId() == null || !RazorpayClient.isConfigured()) {
            return false;
        }
        try {
            RazorpayClient.CapturedPayment _capturedPayment = RazorpayClient.findCapturedPayment(order.getRazorpayOrderId());
            if (_capturedPayment == null) {
                return false;
            }
            OrderServiceInterface.PaymentOutcome outcome = record(order.getRazorpayOrderId(), _capturedPayment.paymentId(), null,
                    _capturedPayment.amountPaise(), "status check", baseUrl).outcome();
            return outcome == OrderServiceInterface.PaymentOutcome.RECORDED || outcome == OrderServiceInterface.PaymentOutcome.ALREADY_PAID;
        } catch (RazorpayClient.PaymentException _exception) {
            LOG.log(Level.FINE, "Razorpay status check failed for order " + order.getId(), _exception);
            return false;
        } catch (RuntimeException _exception) { // e.g. paid, but the database could not record it
            LOG.log(Level.WARNING, "Could not check or record the payment of order " + order.getId(), _exception);
            return false;
        }
    }

    @Override
    public CodSwitch switchToCashOnDelivery(OrderResponseDto order, long userId, String baseUrl) {
        if (reconcile(order, baseUrl)) {
            return CodSwitch.ALREADY_PAID;
        }
        if (!orderService.isCodAllowed(order)) {
            return CodSwitch.NOT_ALLOWED;
        }
        if (!orderService.switchToCashOnDelivery(order.getId(), userId)) {
            return CodSwitch.NOTHING_TO_SWITCH;
        }
        orderNotifier.notify(order.getId(), OrderNotifierInterface.Event.COD_ORDER_PLACED, baseUrl);
        return CodSwitch.SWITCHED;
    }

    private OrderServiceInterface.PaymentResult record(String razorpayOrderId, String paymentId, Long userId, Long amountPaise,
                                              String source, String baseUrl) {
        OrderServiceInterface.PaymentResult _paymentResult =
                orderService.recordOnlinePayment(razorpayOrderId, paymentId, userId, amountPaise);
        switch (_paymentResult.outcome()) {
            case RECORDED -> {
                LOG.info("Payment " + paymentId + " recorded for order " + _paymentResult.orderId() + " (via " + source + ")");
                orderNotifier.notify(_paymentResult.orderId(), OrderNotifierInterface.Event.ONLINE_PAYMENT_SUCCESS, baseUrl);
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
}
