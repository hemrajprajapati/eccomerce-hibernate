package com.ecommerce.dto.product;

import java.math.BigDecimal;

/** A product to add to the catalogue. */
public record ProductRequestDto(String name, String description, BigDecimal price, String imageUrl,
                                int stockQuantity) {
}
