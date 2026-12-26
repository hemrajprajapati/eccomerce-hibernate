package com.ecommerce.dto.auth;

/** /otp/send uses phone; /otp/verify uses both. */
public record OtpRequestDto(String phone, String code) {
}
