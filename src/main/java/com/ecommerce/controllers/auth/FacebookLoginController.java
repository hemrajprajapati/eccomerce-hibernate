package com.ecommerce.controllers.auth;

import java.io.IOException;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.ecommerce.models.auth.AuthProvider;
import com.ecommerce.util.FacebookConfig;

/** Step 1: send the user to Facebook's login dialog with a random CSRF state. */
@WebServlet("/facebook-login")
public class FacebookLoginController extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!FacebookConfig.isConfigured()) {
            OAuthSupport.fail(request, response, "Facebook login is not configured yet. Set FACEBOOK_APP_ID and FACEBOOK_APP_SECRET.");
            return;
        }
        String state = OAuthSupport.newState(request.getSession(), AuthProvider.FACEBOOK);
        response.sendRedirect(FacebookConfig.authorizationUrl(request, state));
    }
}
