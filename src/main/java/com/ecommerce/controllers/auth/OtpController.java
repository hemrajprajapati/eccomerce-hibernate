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
import com.ecommerce.services.OtpService;
import com.ecommerce.services.UserService;
import com.ecommerce.services.ValidationException;
import com.ecommerce.services.serviceInterfaces.OtpServiceInterface;
import com.ecommerce.services.serviceInterfaces.UserServiceInterface;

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
    private final UserServiceInterface userService = new UserService();
    private final OtpServiceInterface otpService = new OtpService();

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

    private void send(HttpServletRequest request, HttpServletResponse response, String phone) throws IOException {
        OtpResponseDto _otpResponseDto = otpService.send(request.getSession(), phone);
        int status = HttpServletResponse.SC_OK;
        if (!_otpResponseDto.isOk()) {
            status = 429;
        }
        Responses.sendJson(response, status, _otpResponseDto);
    }

    private void verify(HttpServletRequest request, HttpServletResponse response, String phone, String code,
                        UserResponseDto _user) throws IOException {
        OtpResponseDto _otpResponseDto;
        try {
            _otpResponseDto = otpService.verify(request.getSession(), _user.getId(), phone, code);
        } catch (RuntimeException _exception) {
            LOG.log(Level.SEVERE, "Could not save verified phone for user " + _user.getId(), _exception);
            Responses.sendJson(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    new OtpResponseDto(false, "We couldn't save your verified number. Please request a new OTP."));
            return;
        }
        int status = HttpServletResponse.SC_OK;
        if (!_otpResponseDto.isOk()) {
            status = HttpServletResponse.SC_BAD_REQUEST;
        }
        Responses.sendJson(response, status, _otpResponseDto);
    }
}
