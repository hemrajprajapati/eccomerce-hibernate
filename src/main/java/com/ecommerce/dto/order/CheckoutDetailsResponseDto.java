package com.ecommerce.dto.order;

/** What the checkout page is prefilled with. */
public final class CheckoutDetailsResponseDto {

    private final DeliveryAddressResponseDto deliveryAddress;
    private final String verifiedPhone;

    /** @param verifiedPhone the mobile number the user proved they own, or null */
    public CheckoutDetailsResponseDto(DeliveryAddressResponseDto deliveryAddress, String verifiedPhone) {
        this.deliveryAddress = deliveryAddress;
        this.verifiedPhone = verifiedPhone;
    }

    public DeliveryAddressResponseDto getDeliveryAddress() { return deliveryAddress; }
    public String getVerifiedPhone() { return verifiedPhone; }
}
