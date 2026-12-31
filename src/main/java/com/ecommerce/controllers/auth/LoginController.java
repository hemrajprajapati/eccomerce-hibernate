package com.ecommerce.controllers.auth;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import com.ecommerce.controllers.admin.AdminFilter;
import com.ecommerce.controllers.common.RequestReader;
import com.ecommerce.controllers.common.Responses;
import com.ecommerce.controllers.order.CartSupport;
import com.ecommerce.dto.auth.LoginRequestDto;
import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.services.AccountDisabledException;
import com.ecommerce.services.UserService;
import com.ecommerce.services.ValidationException;
import com.ecommerce.services.serviceInterfaces.UserServiceInterface;

@WebServlet("/login")
public class LoginController extends HttpServlet {

    /** Session attribute: an internal path to return to after login (set by checkout). */
    public static final String AFTER_LOGIN = "afterLogin";

    private static final Logger LOG = Logger.getLogger(LoginController.class.getName());
    private static final String VIEW = "/WEB-INF/views/login.jsp";

    private final UserServiceInterface userService = new UserService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        LoginRequestDto _loginRequestDto = RequestReader.read(request, LoginRequestDto.class);
        try {
            signIn(request, response, userService.login(_loginRequestDto));
            return;
        } catch (AccountDisabledException _exception) {
            accountDisabled(request, response);
            return;
        } catch (ValidationException _exception) {
            if (Responses.wantsJson(request)) {
                Responses.sendInvalid(response, HttpServletResponse.SC_UNAUTHORIZED, _exception);
                return;
            }
            request.setAttribute("error", _exception.getMessage());
        } catch (RuntimeException _exception) {
            if (Responses.wantsJson(request)) {
                throw _exception; // ErrorFilter logs it and answers 500
            }
            LOG.log(Level.SEVERE, "Login failed", _exception);
            request.setAttribute("error", "Login failed due to a server error. Please try again.");
        }
        request.setAttribute("email", _loginRequestDto.email());
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    /** Tells the user that their account was deactivated. */
    static void accountDisabled(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Responses.failed(request, response, HttpServletResponse.SC_FORBIDDEN, AccountDisabledException.MESSAGE, "/login");
    }

    /** Puts the user in the session (as a DTO, never the entity) and redirects; JSON clients get the user. */
    static void signIn(HttpServletRequest request, HttpServletResponse response, UserResponseDto _user) throws IOException {
        HttpSession session = request.getSession();
        request.changeSessionId(); // prevent session fixation
        session.setAttribute("user", _user);

        // An anonymous visitor's cart becomes part of the user's cart.
        String guestToken = com.ecommerce.util.CartCookie.read(request);
        if (guestToken != null) {
            try {
                CartSupport.CART.mergeGuestCart(guestToken, _user.getId());
            } catch (Exception _exception) {
                java.util.logging.Logger.getLogger(LoginController.class.getName())
                        .log(java.util.logging.Level.WARNING, "Could not merge guest cart", _exception);
            }
            com.ecommerce.util.CartCookie.clear(request, response);
        }
        CartSupport.refreshCount(request, com.ecommerce.models.order.CartOwner.user(_user.getId()));

        if (Responses.wantsJson(request)) {
            Responses.sendJson(response, HttpServletResponse.SC_OK, _user);
            return;
        }
        // Back to checkout if that is where they came from (only our own fixed path is ever stored).
        String after = (String) session.getAttribute(AFTER_LOGIN);
        session.removeAttribute(AFTER_LOGIN);
        if ("/checkout-summary".equals(after)) {
            response.sendRedirect(request.getContextPath() + after);
            return;
        }
        // Admin and staff go to their first back-office page; end users go to the product listing
        String landing = null;
        if (_user.isBackOffice()) {
            landing = AdminFilter.landingPage(_user);
        }
        if (landing == null) {
            landing = "/#products";
        }
        response.sendRedirect(request.getContextPath() + landing);
    }
}
