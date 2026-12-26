package com.ecommerce.controllers.auth;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.ecommerce.controllers.common.RequestReader;
import com.ecommerce.controllers.common.Responses;
import com.ecommerce.controllers.order.CartSupport;
import com.ecommerce.dto.auth.OtpRequestDto;
import com.ecommerce.dto.auth.OtpResponseDto;
import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.services.UserService;
import com.ecommerce.services.PhoneOtp;
import com.ecommerce.services.ValidationException;
import com.ecommerce.util.SmsService;

/**
 * Mobile number verification for checkout, called by js/app.js (POST, JSON, with the X-CSRF-Token header).
 * <ul>
 *   <li>/otp/send   {"phone"}           sends a 6-digit OTP by SMS</li>
 *   <li>/otp/verify {"phone", "code"}   checks it; on success the number is saved as the user's verified number</li>
 * </ul>
 * Responses are JSON: {"ok": bool, "message": "...", "retryAfter": seconds, "devCode": "123456" (dev mode only)}.
 */
@WebServlet({"/otp/send", "/otp/verify"})
public class OtpController extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(OtpController.class.getName());
    private final UserService userService = new UserService();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        UserResponseDto _user = CartSupport.currentUser(request);
        if (_user == null) {
            Responses.sendJson(response, HttpServletResponse.SC_UNAUTHORIZED,
                    new OtpResponseDto(false, "Please log in again."));
            return;
        }
        OtpRequestDto _otpRequestDto = RequestReader.read(request, OtpRequestDto.class);
        String phone;
        try {
            phone = userService.validPhone(_otpRequestDto);
        } catch (ValidationException _exception) {
            Responses.sendJson(response, HttpServletResponse.SC_BAD_REQUEST,
                    new OtpResponseDto(false, _exception.getMessage()));
            return;
        }
        if (request.getServletPath().equals("/otp/send")) {
            send(request, response, phone);
        } else {
            verify(request, response, phone, _otpRequestDto.code(), _user);
        }
    }

    private static void send(HttpServletRequest request, HttpServletResponse response, String phone) throws IOException {
        PhoneOtp.Result _otpResult = PhoneOtp.issue(request.getSession(), phone);
        if (!_otpResult.ok()) {
            Responses.sendJson(response, 429,
                    new OtpResponseDto(false, _otpResult.message(), _otpResult.retryAfterSeconds(), null));
            return;
        }
        boolean sent = SmsService.send(phone,
                _otpResult.code() + " is your ShopEase OTP to confirm your order. Valid for 5 minutes. Do not share it.");
        if (!sent) {
            Responses.sendJson(response, 429, new OtpResponseDto(false,
                    "We couldn't send the SMS. Please try again shortly.", _otpResult.retryAfterSeconds(), null));
            return;
        }
        String devCode = null;
        if (SmsService.isDevMode()) {
            devCode = _otpResult.code(); // no SMS provider configured: show the code so the flow can be tested locally
        }
        Responses.sendJson(response, HttpServletResponse.SC_OK,
                new OtpResponseDto(true, _otpResult.message(), _otpResult.retryAfterSeconds(), devCode));
    }

    private void verify(HttpServletRequest request, HttpServletResponse response, String phone, String code,
                        UserResponseDto _user) throws IOException {
        PhoneOtp.Result _otpResult = PhoneOtp.verify(request.getSession(), phone, code);
        if (!_otpResult.ok()) {
            Responses.sendJson(response, HttpServletResponse.SC_BAD_REQUEST,
                    new OtpResponseDto(false, _otpResult.message()));
            return;
        }
        try {
            userService.setVerifiedPhone(_user.getId(), phone); // checked again when the order is placed
        } catch (RuntimeException _exception) {
            LOG.log(Level.SEVERE, "Could not save verified phone for user " + _user.getId(), _exception);
            Responses.sendJson(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    new OtpResponseDto(false, "We couldn't save your verified number. Please request a new OTP."));
            return;
        }
        Responses.sendJson(response, HttpServletResponse.SC_OK, new OtpResponseDto(true, _otpResult.message()));
    }
}
