package com.ecommerce.services;

import java.util.function.Predicate;

import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.models.order.OrderStatus;
import com.ecommerce.models.payment.PaymentMethod;
import com.ecommerce.models.payment.PaymentStatus;

/** Quick filters for the admin order report, payments report and dashboard (URL parameter "view"). */
public enum OrderView {
    ALL("All orders", "bi-list-ul", _orderResponseDto -> true),
    PAID("Payment successful", "bi-check-circle", _orderResponseDto -> _orderResponseDto.getPaymentStatus() == PaymentStatus.PAID),
    COD("Cash on Delivery", "bi-cash-coin",
            _orderResponseDto -> _orderResponseDto.getPaymentMethod() == PaymentMethod.COD
                    && _orderResponseDto.getStatus() != OrderStatus.CANCELLED),
    CANCELLED("Cancelled", "bi-x-circle", _orderResponseDto -> _orderResponseDto.getStatus() == OrderStatus.CANCELLED);

    private final String label;
    private final String icon;
    private final Predicate<OrderResponseDto> test;

    OrderView(String label, String icon, Predicate<OrderResponseDto> test) {
        this.label = label;
        this.icon = icon;
        this.test = test;
    }

    public String getLabel() { return label; }
    public String getIcon() { return icon; }
    public String getKey() { return name().toLowerCase(); }
    public boolean matches(OrderResponseDto _orderResponseDto) { return test.test(_orderResponseDto); }

    /** "paid" -> PAID; anything unknown -> ALL. */
    public static OrderView parse(String value) {
        if (value != null) {
            for (OrderView _orderView : values()) {
                if (_orderView.getKey().equalsIgnoreCase(value.trim())) {
                    return _orderView;
                }
            }
        }
        return ALL;
    }
}
