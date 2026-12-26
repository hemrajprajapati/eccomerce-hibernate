package com.ecommerce.dto.payment;

import org.json.JSONObject;

/** The parts of a Razorpay webhook event we use. The payment fields are null for events we ignore. */
public record RazorpayWebhookRequestDto(String event, String orderId, String paymentId, String currency,
                                        Long amountPaise) {

    /** Throws JSONException if a payment event lacks its payment. */
    public static RazorpayWebhookRequestDto fromJson(JSONObject json) {
        String event = json.optString("event");
        if (!isPaymentEvent(event)) {
            return new RazorpayWebhookRequestDto(event, null, null, null, null);
        }
        JSONObject payment = json.getJSONObject("payload").getJSONObject("payment").getJSONObject("entity");
        return new RazorpayWebhookRequestDto(event, payment.optString("order_id", null), payment.getString("id"),
                payment.optString("currency"), payment.getLong("amount"));
    }

    public boolean isPaymentEvent() {
        return isPaymentEvent(event);
    }

    private static boolean isPaymentEvent(String event) {
        return "payment.captured".equals(event) || "order.paid".equals(event);
    }
}
