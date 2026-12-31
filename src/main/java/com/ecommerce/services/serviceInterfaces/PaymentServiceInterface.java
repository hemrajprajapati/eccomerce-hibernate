package com.ecommerce.services.serviceInterfaces;

import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.dto.payment.PaymentRequestDto;
import com.ecommerce.dto.payment.RazorpayWebhookRequestDto;
import com.ecommerce.services.ValidationException;

/**
 * Online payments with Razorpay. Records successful payments from any of the three places we learn about them,
 * and sends the receipt emails exactly once:
 * <ol>
 *   <li>the browser callback after Razorpay Checkout ({@link #confirmCheckout});</li>
 *   <li>Razorpay's webhook ({@link #recordWebhook}), which arrives even if the customer closed the browser;</li>
 *   <li>asking Razorpay when a pending online order is viewed ({@link #reconcile}), for setups that
 *       can't receive webhooks, such as localhost.</li>
 * </ol>
 */
public interface PaymentServiceInterface {

    /** The Razorpay order to pay, created on first use. If there is none, the error says why. */
    PaymentStart start(OrderResponseDto order);

    /** Result of {@link #start}: the Razorpay order ID, and why payment can't start (or null). */
    record PaymentStart(String razorpayOrderId, String error) {
    }

    /**
     * Records the payment reported by the customer's browser, after checking Razorpay's signature.
     * Throws ValidationException if the signature or the order is wrong. A RuntimeException means the money was
     * taken but could not be recorded yet; the webhook, or the next view of the order, records it later.
     */
    OrderServiceInterface.PaymentResult confirmCheckout(OrderResponseDto order, PaymentRequestDto _paymentRequestDto,
            long userId, String baseUrl) throws ValidationException;

    /**
     * Records the payment in a webhook whose signature the caller has checked. Returns what was done, for
     * Razorpay's webhook log. Other events, and payments that are not in INR, are ignored.
     */
    String recordWebhook(RazorpayWebhookRequestDto _webhookRequestDto, String baseUrl);

    /**
     * If this online order is still unpaid, asks Razorpay whether it was in fact paid, and records it.
     * Returns true if the order is now paid. Never throws: a failed check just leaves the order as it was.
     */
    boolean reconcile(OrderResponseDto order, String baseUrl);

    /** Pays an unpaid online order by Cash on Delivery instead, if it isn't paid yet and the amount allows it. */
    CodSwitch switchToCashOnDelivery(OrderResponseDto order, long userId, String baseUrl);

    /** What {@link #switchToCashOnDelivery} did. */
    enum CodSwitch {
        SWITCHED,
        /** The online payment had arrived after all. */
        ALREADY_PAID,
        /** The total is above the Cash on Delivery limit. */
        NOT_ALLOWED,
        /** The order is not a pending online order. */
        NOTHING_TO_SWITCH
    }
}
