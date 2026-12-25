package com.ecommerce.service;

import com.ecommerce.model.CustomerOrder;
import com.ecommerce.model.OrderStatus;
import com.ecommerce.model.PaymentMethod;
import com.ecommerce.model.PaymentStatus;

import java.util.function.Predicate;

/** Quick filters for the admin order report, payments report and dashboard (URL parameter "view"). */
public enum OrderView {
    ALL("All orders", "bi-list-ul", o -> true),
    PAID("Payment successful", "bi-check-circle", o -> o.getPaymentStatus() == PaymentStatus.PAID),
    COD("Cash on Delivery", "bi-cash-coin",
            o -> o.getPaymentMethod() == PaymentMethod.COD && o.getStatus() != OrderStatus.CANCELLED),
    CANCELLED("Cancelled", "bi-x-circle", o -> o.getStatus() == OrderStatus.CANCELLED);

    private final String label;
    private final String icon;
    private final Predicate<CustomerOrder> test;

    OrderView(String label, String icon, Predicate<CustomerOrder> test) {
        this.label = label;
        this.icon = icon;
        this.test = test;
    }

    public String getLabel() { return label; }
    public String getIcon() { return icon; }
    public String getKey() { return name().toLowerCase(); }
    public boolean matches(CustomerOrder o) { return test.test(o); }

    /** "paid" -> PAID; anything unknown -> ALL. */
    public static OrderView parse(String value) {
        if (value != null) {
            for (OrderView v : values()) {
                if (v.getKey().equalsIgnoreCase(value.trim())) return v;
            }
        }
        return ALL;
    }
}
