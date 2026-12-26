package com.ecommerce.dto.order;

import java.math.BigDecimal;

import com.ecommerce.services.CartSummary;

/** One product line of the cart, at the product's current price. */
public final class CartLineResponseDto {

    private final long productId;
    private final String name;
    private final String imageUrl;
    private final BigDecimal unitPrice;
    private final int quantity;
    private final BigDecimal lineTotal;
    private final int stockQuantity;
    private final boolean available;
    private final boolean atStockLimit;

    private CartLineResponseDto(CartSummary.Line _line) {
        this.productId = _line.getProductId();
        this.name = _line.getName();
        this.imageUrl = _line.getImageUrl();
        this.unitPrice = _line.getUnitPrice();
        this.quantity = _line.getQuantity();
        this.lineTotal = _line.getLineTotal();
        this.stockQuantity = _line.getStockQuantity();
        this.available = _line.isAvailable();
        this.atStockLimit = _line.isAtStockLimit();
    }

    public static CartLineResponseDto fromLine(CartSummary.Line _line) {
        return new CartLineResponseDto(_line);
    }

    public long getProductId() { return productId; }
    public String getName() { return name; }
    public String getImageUrl() { return imageUrl; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public int getQuantity() { return quantity; }
    public BigDecimal getLineTotal() { return lineTotal; }
    public int getStockQuantity() { return stockQuantity; }
    /** True if the requested quantity is still in stock. */
    public boolean isAvailable() { return available; }
    public boolean isAtStockLimit() { return atStockLimit; }
}
