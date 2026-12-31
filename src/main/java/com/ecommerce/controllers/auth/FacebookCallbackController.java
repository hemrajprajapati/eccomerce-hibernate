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
import com.ecommerce.util.FacebookConfig;
import com.ecommerce.util.OAuthException;

/** Step 2: Facebook redirects back here with ?code=...&state=... (or ?error=...). */
@WebServlet("/facebook-callback")
public class FacebookCallbackController extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(FacebookCallbackController.class.getName());

    private final UserServiceInterface userService = new UserService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!OAuthSupport.consumeState(request, AuthProvider.FACEBOOK)) {
            OAuthSupport.fail(request, response, "Your Facebook login request expired or was invalid. Please try again.");
            return;
        }
        if (request.getParameter("error") != null) {
            OAuthSupport.fail(request, response, OAuthSupport.providerErrorMessage(request, AuthProvider.FACEBOOK));
            return;
        }
        String code = request.getParameter("code");
        if (code == null || code.isBlank() || !FacebookConfig.isConfigured()) {
            OAuthSupport.fail(request, response, "Facebook login failed. Please try again.");
            return;
        }
        try {
            UserResponseDto _user = userService.loginWithSocial(FacebookConfig.fetchProfile(code, request));
            LoginController.signIn(request, response, _user);
        } catch (AccountDisabledException _exception) {
            LoginController.accountDisabled(request, response);
        } catch (ValidationException _exception) {
            OAuthSupport.fail(request, response, _exception.getMessage());
        } catch (OAuthException _exception) {
            LOG.log(Level.WARNING, "Facebook OAuth failed", _exception);
            OAuthSupport.fail(request, response, "We couldn't sign you in with Facebook. Please try again.");
        } catch (RuntimeException _exception) {
            LOG.log(Level.SEVERE, "Facebook sign-in: server error", _exception);
            OAuthSupport.fail(request, response, "Sign-in failed due to a server error. Please try again.");
        }
    }
}
