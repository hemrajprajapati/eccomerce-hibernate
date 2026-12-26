package com.ecommerce.models.order;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Where an order is delivered (and, for Cash on Delivery, where the cash is collected).
 * Stored on the order itself so later changes don't alter past orders.
 */
@Embeddable
public class DeliveryAddress {

    private static final Pattern PHONE = Pattern.compile("[6-9]\\d{9}");
    private static final Pattern PINCODE = Pattern.compile("[1-9]\\d{5}");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern CITY = Pattern.compile("[\\p{L} .'-]{2,60}");

    @Column(name = "ship_name", length = 100)
    private String fullName;

    @Column(name = "ship_phone", length = 15)
    private String phone;

    /** Where the order and payment receipts are emailed. */
    @Column(name = "ship_email", length = 150)
    private String email;

    @Column(name = "ship_address", length = 255)
    private String addressLine;

    @Column(name = "ship_city", length = 60)
    private String city;

    @Column(name = "ship_pincode", length = 6)
    private String pincode;

    public DeliveryAddress() {
    }

    public DeliveryAddress(String fullName, String phone, String email, String addressLine, String city, String pincode) {
        this.fullName = clean(fullName);
        this.phone = normalizePhone(phone);
        this.email = email == null ? "" : email.trim().toLowerCase();
        this.addressLine = clean(addressLine);
        this.city = clean(city);
        this.pincode = pincode == null ? "" : pincode.replaceAll("\\s", "");
    }

    /** Field name -> error message; empty when the address is valid. */
    public Map<String, String> validate() {
        Map<String, String> errors = new LinkedHashMap<>();
        if (fullName.length() < 2 || fullName.length() > 100) {
            errors.put("shipName", "Enter the receiver's full name.");
        }
        if (!PHONE.matcher(phone).matches()) {
            errors.put("shipPhone", "Enter a valid 10-digit mobile number.");
        }
        if (email.length() > 150 || !EMAIL.matcher(email).matches()) {
            errors.put("shipEmail", "Enter a valid email address for your receipt.");
        }
        if (addressLine.length() < 10 || addressLine.length() > 255) {
            errors.put("shipAddress", "Enter the full address: house no., street and area (10–255 characters).");
        }
        if (!CITY.matcher(city).matches()) {
            errors.put("shipCity", "Enter a valid city.");
        }
        if (!PINCODE.matcher(pincode).matches()) {
            errors.put("shipPincode", "Enter a valid 6-digit PIN code.");
        }
        return errors;
    }

    /** Trims and collapses whitespace (including newlines from the textarea). */
    private static String clean(String _text) {
        return _text == null ? "" : _text.trim().replaceAll("\\s+", " ");
    }

    /** The phone as typed, normalised to 10 digits (for comparing with a verified number). */
    public static String normalize(String phone) {
        return normalizePhone(phone);
    }

    /** Accepts "98765 43210", "+91 9876543210" or "09876543210" and keeps the 10 digits. */
    private static String normalizePhone(String _text) {
        if (_text == null) return "";
        String digits = _text.replaceAll("[\\s()-]", "");
        if (digits.startsWith("+91")) digits = digits.substring(3);
        else if (digits.length() == 12 && digits.startsWith("91")) digits = digits.substring(2);
        else if (digits.length() == 11 && digits.startsWith("0")) digits = digits.substring(1);
        return digits;
    }

    public boolean isPresent() {
        return fullName != null && !fullName.isEmpty();
    }

    /** One line for reports and CSV, e.g. "Asha Rao, 12 MG Road, Pune 411001, Ph 9876543210". */
    public String getOneLine() {
        if (!isPresent()) return "";
        return fullName + ", " + addressLine + ", " + city + " " + pincode + ", Ph " + phone;
    }

    public String getFullName() { return fullName; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public String getAddressLine() { return addressLine; }
    public String getCity() { return city; }
    public String getPincode() { return pincode; }
}
