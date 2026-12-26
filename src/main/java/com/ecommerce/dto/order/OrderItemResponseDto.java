package com.ecommerce.dto.order;

import java.math.BigDecimal;

import com.ecommerce.models.order.OrderItem;

/** One line of an order, with the product flattened to its ID and name. */
public final class OrderItemResponseDto {

    private final Long productId;
    private final String productName;
    private final int quantity;
    private final BigDecimal unitPrice;
    private final BigDecimal lineTotal;

    private OrderItemResponseDto(OrderItem _orderItem) {
        this.productId = _orderItem.getProduct().getId();
        this.productName = _orderItem.getProduct().getName();
        this.quantity = _orderItem.getQuantity();
        this.unitPrice = _orderItem.getUnitPrice();
        this.lineTotal = _orderItem.getLineTotal();
    }

    /** The item's product must be loaded. */
    public static OrderItemResponseDto fromEntity(OrderItem _orderItem) {
        return new OrderItemResponseDto(_orderItem);
    }

    public Long getProductId() { return productId; }
    public String getProductName() { return productName; }
    public int getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getLineTotal() { return lineTotal; }
}
