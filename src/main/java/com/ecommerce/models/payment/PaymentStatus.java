package com.ecommerce.models.payment;

/** Whether the money for an order has been received. For Cash on Delivery it becomes PAID on delivery. */
public enum PaymentStatus {
    PENDING("Payment pending"),
    PAID("Paid");

    private final String label;

    PaymentStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
