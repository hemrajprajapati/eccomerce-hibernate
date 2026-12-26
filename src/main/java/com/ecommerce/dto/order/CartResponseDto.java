package com.ecommerce.dto.order;

import java.math.BigDecimal;
import java.util.List;

import com.ecommerce.services.CartSummary;

/** The cart with its charges, as calculated by {@link CartSummary}. */
public final class CartResponseDto {

    private final List<CartLineResponseDto> lines;
    private final int itemCount;
    private final BigDecimal subtotal;
    private final BigDecimal taxPercent;
    private final BigDecimal taxAmount;
    private final BigDecimal deliveryFee;
    private final boolean freeDelivery;
    private final BigDecimal freeDeliveryAbove;
    private final BigDecimal amountForFreeDelivery;
    private final BigDecimal total;
    private final boolean codAvailable;
    private final BigDecimal codMaxAmount;

    private CartResponseDto(CartSummary _cartSummary) {
        this.lines = _cartSummary.getLines().stream().map(CartLineResponseDto::fromLine).toList();
        this.itemCount = _cartSummary.getItemCount();
        this.subtotal = _cartSummary.getSubtotal();
        this.taxPercent = _cartSummary.getTaxPercent();
        this.taxAmount = _cartSummary.getTaxAmount();
        this.deliveryFee = _cartSummary.getDeliveryFee();
        this.freeDelivery = _cartSummary.isFreeDelivery();
        this.freeDeliveryAbove = _cartSummary.getFreeDeliveryAbove();
        this.amountForFreeDelivery = _cartSummary.getAmountForFreeDelivery();
        this.total = _cartSummary.getTotal();
        this.codAvailable = _cartSummary.isCodAvailable();
        this.codMaxAmount = _cartSummary.getCodMaxAmount();
    }

    public static CartResponseDto fromSummary(CartSummary _cartSummary) {
        return new CartResponseDto(_cartSummary);
    }

    public List<CartLineResponseDto> getLines() { return lines; }
    public boolean isEmpty() { return lines.isEmpty(); }
    public int getItemCount() { return itemCount; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getTaxPercent() { return taxPercent; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public BigDecimal getDeliveryFee() { return deliveryFee; }
    /** Use this in JSP rather than "deliveryFee == 0": EL compares BigDecimals with equals(), where 0.00 != 0. */
    public boolean isFreeDelivery() { return freeDelivery; }
    public BigDecimal getFreeDeliveryAbove() { return freeDeliveryAbove; }
    /** How much more to spend for free delivery (0 when already free). */
    public BigDecimal getAmountForFreeDelivery() { return amountForFreeDelivery; }
    public BigDecimal getTotal() { return total; }
    public boolean isCodAvailable() { return codAvailable; }
    public BigDecimal getCodMaxAmount() { return codMaxAmount; }
}
