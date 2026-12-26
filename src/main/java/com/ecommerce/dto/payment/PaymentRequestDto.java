package com.ecommerce.dto.payment;

/**
 * POST /payment. action=verify sends the three values Razorpay Checkout returned (razorpay_order_id,
 * razorpay_payment_id, razorpay_signature); action=cod switches the order to Cash on Delivery.
 * The amount is never accepted from the client.
 */
public record PaymentRequestDto(String action, Long id, Long orderId, String razorpayOrderId,
                                String razorpayPaymentId, String razorpaySignature) {

    /** The order may be named by id or orderId. */
    public Long requestedOrderId() {
        if (id == null) {
            return orderId;
        } else {
            return id;
        }
    }
}
