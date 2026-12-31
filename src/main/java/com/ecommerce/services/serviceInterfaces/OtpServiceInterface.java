package com.ecommerce.services.serviceInterfaces;

import jakarta.servlet.http.HttpSession;

import com.ecommerce.dto.auth.OtpResponseDto;
import com.ecommerce.services.PhoneOtp;

/** Proves by SMS that a customer owns their mobile number. {@link PhoneOtp} holds the codes and limits. */
public interface OtpServiceInterface {

    /** Sends a new code to the number, if the limits allow. */
    OtpResponseDto send(HttpSession session, String phone);

    /** Checks a code; if it is right, saves the number as the user's verified number. */
    OtpResponseDto verify(HttpSession session, long userId, String phone, String code);
}
