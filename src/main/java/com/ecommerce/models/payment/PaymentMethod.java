package com.ecommerce.models.payment;

/** How the customer pays: cash to the delivery partner, or online through Razorpay (cards, UPI, netbanking, wallets). */
public enum PaymentMethod {
    COD("Cash on Delivery"),
    ONLINE("Paid Online (Razorpay)");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** The method named by a form value, or null if it is not one we accept. */
    public static PaymentMethod parse(String value) {
        for (PaymentMethod _paymentMethod : values()) {
            if (_paymentMethod.name().equals(value)) return _paymentMethod;
        }
        return null;
    }
}
