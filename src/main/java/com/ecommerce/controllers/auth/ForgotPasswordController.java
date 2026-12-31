package com.ecommerce.controllers.auth;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.ecommerce.controllers.common.RequestReader;
import com.ecommerce.controllers.common.Responses;
import com.ecommerce.dto.auth.ForgotPasswordRequestDto;
import com.ecommerce.dto.auth.PasswordResetRequestDto;
import com.ecommerce.dto.common.MessageResponseDto;
import com.ecommerce.services.UserService;
import com.ecommerce.services.ValidationException;
import com.ecommerce.services.serviceInterfaces.UserServiceInterface;

/**
 * Two-step reset: (1) verify the email is registered, (2) set a new password.
 * The verified email is kept server-side in the session, not in a hidden form field.
 *
 * NOTE: for a production store, replace step 1 with an emailed, single-use, expiring token.
 */
@WebServlet("/forgot-password")
public class ForgotPasswordController extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(ForgotPasswordController.class.getName());
    private static final String VIEW = "/WEB-INF/views/forgot-password.jsp";
    private static final String RESET_EMAIL = "resetEmail";

    private final UserServiceInterface userService = new UserService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        if (request.getSession(false) != null) {
            request.getSession().removeAttribute(RESET_EMAIL);
        }
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        ForgotPasswordRequestDto _forgotPasswordRequestDto = RequestReader.read(request, ForgotPasswordRequestDto.class);
        try {
            if (_forgotPasswordRequestDto.isReset()) {
                handleReset(request, response);
            } else {
                handleVerify(request, response, _forgotPasswordRequestDto);
            }
        } catch (RuntimeException _exception) {
            if (Responses.wantsJson(request)) {
                throw _exception; // ErrorFilter logs it and answers 500
            }
            LOG.log(Level.SEVERE, "Password reset failed", _exception);
            request.setAttribute("error", "Something went wrong. Please try again.");
            request.getRequestDispatcher(VIEW).forward(request, response);
        }
    }

    private void handleVerify(HttpServletRequest request, HttpServletResponse response,
                              ForgotPasswordRequestDto _forgotPasswordRequestDto) throws ServletException, IOException {
        request.setAttribute("email", _forgotPasswordRequestDto.email());
        try {
            String verifiedEmail = userService.verifyResetEmail(_forgotPasswordRequestDto);
            request.getSession().setAttribute(RESET_EMAIL, verifiedEmail);
            if (Responses.wantsJson(request)) {
                Responses.sendJson(response, HttpServletResponse.SC_OK,
                        MessageResponseDto.done("Email verified. Now choose a new password.", null));
                return;
            }
            request.setAttribute("verified", true);
        } catch (ValidationException _exception) {
            if (Responses.wantsJson(request)) {
                Responses.sendInvalid(response, HttpServletResponse.SC_BAD_REQUEST, _exception);
                return;
            }
            request.setAttribute("error", _exception.getMessage());
        }
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    private void handleReset(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        var session = request.getSession(false);
        String email;
        if (session == null) {
            email = null;
        } else {
            email = (String) session.getAttribute(RESET_EMAIL);
        }
        try {
            if (email == null) {
                throw new ValidationException("Please verify your email first.");
            }
            userService.resetPassword(email, RequestReader.read(request, PasswordResetRequestDto.class));
        } catch (ValidationException _exception) {
            if (Responses.wantsJson(request)) {
                Responses.sendInvalid(response, HttpServletResponse.SC_BAD_REQUEST, _exception);
                return;
            }
            request.setAttribute("error", _exception.getMessage());
            if (email != null) {
                request.setAttribute("email", email);
                request.setAttribute("verified", true);
            }
            request.getRequestDispatcher(VIEW).forward(request, response);
            return;
        }
        session.removeAttribute(RESET_EMAIL);
        Responses.done(request, response, "Your password has been reset. Please log in.", "/login");
    }
}
