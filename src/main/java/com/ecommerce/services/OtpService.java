package com.ecommerce.services;

import jakarta.servlet.http.HttpSession;

import com.ecommerce.dto.auth.OtpResponseDto;
import com.ecommerce.services.serviceInterfaces.OtpServiceInterface;
import com.ecommerce.services.serviceInterfaces.UserServiceInterface;
import com.ecommerce.util.SmsService;

/** {@link OtpServiceInterface} using {@link PhoneOtp} and {@link SmsService}. */
public class OtpService implements OtpServiceInterface {

    private final UserServiceInterface userService;

    public OtpService() {
        this(new UserService());
    }

    public OtpService(UserServiceInterface userService) {
        this.userService = userService;
    }

    @Override
    public OtpResponseDto send(HttpSession session, String phone) {
        PhoneOtp.Result _otpResult = PhoneOtp.issue(session, phone);
        if (!_otpResult.ok()) {
            return new OtpResponseDto(false, _otpResult.message(), _otpResult.retryAfterSeconds(), null);
        }
        boolean sent = SmsService.send(phone,
                _otpResult.code() + " is your ShopEase OTP to confirm your order. Valid for 5 minutes. Do not share it.");
        if (!sent) {
            return new OtpResponseDto(false, "We couldn't send the SMS. Please try again shortly.",
                    _otpResult.retryAfterSeconds(), null);
        }
        String devCode = null;
        if (SmsService.isDevMode()) {
            devCode = _otpResult.code(); // no SMS provider configured: show the code so the flow can be tested locally
        }
        return new OtpResponseDto(true, _otpResult.message(), _otpResult.retryAfterSeconds(), devCode);
    }

    @Override
    public OtpResponseDto verify(HttpSession session, long userId, String phone, String code) {
        PhoneOtp.Result _otpResult = PhoneOtp.verify(session, phone, code);
        if (_otpResult.ok()) {
            userService.setVerifiedPhone(userId, phone); // checked again when the order is placed
        }
        return new OtpResponseDto(_otpResult.ok(), _otpResult.message());
    }
}
