package com.ecommerce.dto.order;

import java.math.BigDecimal;

import com.ecommerce.models.order.CartItem;
import com.ecommerce.models.product.Product;

/** One stored cart line with its product's current price and stock, before any charges are calculated. */
public final class CartItemResponseDto {

    private final Long productId;
    private final String productName;
    private final String imageUrl;
    private final BigDecimal unitPrice;
    private final int quantity;
    private final int stockQuantity;

    private CartItemResponseDto(CartItem _cartItem) {
        Product _product = _cartItem.getProduct();
        this.productId = _product.getId();
        this.productName = _product.getName();
        this.imageUrl = _product.getImageUrl();
        this.unitPrice = _product.getPrice();
        this.quantity = _cartItem.getQuantity();
        this.stockQuantity = _product.getStockQuantity();
    }

    /** The item's product must be loaded. */
    public static CartItemResponseDto fromEntity(CartItem _cartItem) {
        return new CartItemResponseDto(_cartItem);
    }

    public Long getProductId() { return productId; }
    public String getProductName() { return productName; }
    public String getImageUrl() { return imageUrl; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public int getQuantity() { return quantity; }
    public int getStockQuantity() { return stockQuantity; }
}
