package com.ecommerce.dto.order;

import com.ecommerce.models.payment.PaymentMethod;

/** Delivery address and payment method for a new order. The items and amounts come from the stored cart. */
public record CheckoutRequestDto(String shipName, String shipPhone, String shipEmail, String shipAddress,
                                 String shipCity, String shipPincode, PaymentMethod paymentMethod) {
}
