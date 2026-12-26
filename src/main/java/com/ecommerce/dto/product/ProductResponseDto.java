package com.ecommerce.dto.product;

import java.math.BigDecimal;

import com.ecommerce.models.product.Product;

/** A product as shown in the shop. */
public final class ProductResponseDto {

    private final Long id;
    private final String name;
    private final String description;
    private final BigDecimal price;
    private final String imageUrl;
    private final int stockQuantity;

    private ProductResponseDto(Product _product) {
        this.id = _product.getId();
        this.name = _product.getName();
        this.description = _product.getDescription();
        this.price = _product.getPrice();
        this.imageUrl = _product.getImageUrl();
        this.stockQuantity = _product.getStockQuantity();
    }

    public static ProductResponseDto fromEntity(Product _product) {
        return new ProductResponseDto(_product);
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public BigDecimal getPrice() { return price; }
    public String getImageUrl() { return imageUrl; }
    public int getStockQuantity() { return stockQuantity; }
}
