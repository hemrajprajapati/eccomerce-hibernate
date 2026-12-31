package com.ecommerce.controllers.auth;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.models.auth.AuthProvider;
import com.ecommerce.services.AccountDisabledException;
import com.ecommerce.services.UserService;
import com.ecommerce.services.ValidationException;
import com.ecommerce.services.serviceInterfaces.UserServiceInterface;
import com.ecommerce.util.GoogleConfig;
import com.ecommerce.util.OAuthException;

/** Step 2: Google redirects back here with ?code=...&state=... (or ?error=...). */
@WebServlet("/google-callback")
public class GoogleCallbackController extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(GoogleCallbackController.class.getName());

    private final UserServiceInterface userService = new UserService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String verifier = (String) request.getSession().getAttribute(GoogleLoginController.VERIFIER_ATTR);
        request.getSession().removeAttribute(GoogleLoginController.VERIFIER_ATTR); // single use

        if (!OAuthSupport.consumeState(request, AuthProvider.GOOGLE) || verifier == null) {
            OAuthSupport.fail(request, response, "Your Google sign-in request expired or was invalid. Please try again.");
            return;
        }
        if (request.getParameter("error") != null) {
            OAuthSupport.fail(request, response, OAuthSupport.providerErrorMessage(request, AuthProvider.GOOGLE));
            return;
        }
        String code = request.getParameter("code");
        if (code == null || code.isBlank() || !GoogleConfig.isConfigured()) {
            OAuthSupport.fail(request, response, "Google sign-in failed. Please try again.");
            return;
        }
        try {
            UserResponseDto _user = userService.loginWithSocial(GoogleConfig.fetchProfile(code, verifier, request));
            LoginController.signIn(request, response, _user);
        } catch (AccountDisabledException _exception) {
            LoginController.accountDisabled(request, response);
        } catch (ValidationException _exception) {
            OAuthSupport.fail(request, response, _exception.getMessage());
        } catch (OAuthException _exception) {
            LOG.log(Level.WARNING, "Google OAuth failed", _exception);
            OAuthSupport.fail(request, response, "We couldn't sign you in with Google. Please try again.");
        } catch (RuntimeException _exception) {
            LOG.log(Level.SEVERE, "Google sign-in: server error", _exception);
            OAuthSupport.fail(request, response, "Sign-in failed due to a server error. Please try again.");
        }
    }
}
