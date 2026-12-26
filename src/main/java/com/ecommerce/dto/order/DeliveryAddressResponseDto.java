package com.ecommerce.dto.order;

import com.ecommerce.models.order.DeliveryAddress;

/** Where an order is delivered. */
public final class DeliveryAddressResponseDto {

    private final String fullName;
    private final String phone;
    private final String email;
    private final String addressLine;
    private final String city;
    private final String pincode;
    private final String oneLine;
    private final boolean present;

    private DeliveryAddressResponseDto(DeliveryAddress _deliveryAddress) {
        this.fullName = _deliveryAddress.getFullName();
        this.phone = _deliveryAddress.getPhone();
        this.email = _deliveryAddress.getEmail();
        this.addressLine = _deliveryAddress.getAddressLine();
        this.city = _deliveryAddress.getCity();
        this.pincode = _deliveryAddress.getPincode();
        this.oneLine = _deliveryAddress.getOneLine();
        this.present = _deliveryAddress.isPresent();
    }

    /** Null for null: old orders have no address. */
    public static DeliveryAddressResponseDto fromEntity(DeliveryAddress _deliveryAddress) {
        if (_deliveryAddress == null) {
            return null;
        } else {
            return new DeliveryAddressResponseDto(_deliveryAddress);
        }
    }

    public String getFullName() { return fullName; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public String getAddressLine() { return addressLine; }
    public String getCity() { return city; }
    public String getPincode() { return pincode; }
    public String getOneLine() { return oneLine; }
    public boolean isPresent() { return present; }
}
