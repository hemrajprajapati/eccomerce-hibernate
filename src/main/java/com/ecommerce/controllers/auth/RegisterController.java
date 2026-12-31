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
import com.ecommerce.dto.auth.RegisterRequestDto;
import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.services.UserService;
import com.ecommerce.services.ValidationException;
import com.ecommerce.services.serviceInterfaces.UserServiceInterface;

@WebServlet("/register")
public class RegisterController extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(RegisterController.class.getName());
    private static final String VIEW = "/WEB-INF/views/register.jsp";

    private final UserServiceInterface userService = new UserService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        RegisterRequestDto _registerRequestDto = RequestReader.read(request, RegisterRequestDto.class);
        try {
            UserResponseDto _user = userService.register(_registerRequestDto);
            if (Responses.wantsJson(request)) {
                Responses.sendJson(response, HttpServletResponse.SC_CREATED, _user);
            } else {
                Responses.done(request, response, "Registration successful! Please log in.", "/login");
            }
            return;
        } catch (ValidationException _exception) {
            if (Responses.wantsJson(request)) {
                Responses.sendInvalid(response, HttpServletResponse.SC_BAD_REQUEST, _exception);
                return;
            }
            request.setAttribute("error", _exception.getMessage());
        } catch (RuntimeException _exception) {
            if (Responses.wantsJson(request)) {
                throw _exception; // ErrorFilter logs it and answers 500
            }
            LOG.log(Level.SEVERE, "Registration failed", _exception);
            request.setAttribute("error", "Registration failed due to a server error. Please try again.");
        }
        // Show the form again with what the user typed (never the passwords).
        request.setAttribute("fullName", _registerRequestDto.fullName());
        request.setAttribute("email", _registerRequestDto.email());
        request.getRequestDispatcher(VIEW).forward(request, response);
    }
}
