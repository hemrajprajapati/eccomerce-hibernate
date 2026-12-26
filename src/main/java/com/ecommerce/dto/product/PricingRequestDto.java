package com.ecommerce.dto.product;

/** The pricing form as typed; PricingService checks and converts the numbers. */
public record PricingRequestDto(String gstPercent, String deliveryFee, String freeDeliveryAbove,
                                String codMaxAmount, String maxQtyPerItem) {
}
