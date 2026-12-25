package com.ecommerce.controller;

import com.ecommerce.model.AuthProvider;
import com.ecommerce.util.FacebookConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** Step 1: send the user to Facebook's login dialog with a random CSRF state. */
@WebServlet("/facebook-login")
public class FacebookLoginServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!FacebookConfig.isConfigured()) {
            OAuthSupport.fail(req, resp, "Facebook login is not configured yet. Set FACEBOOK_APP_ID and FACEBOOK_APP_SECRET.");
            return;
        }
        String state = OAuthSupport.newState(req.getSession(), AuthProvider.FACEBOOK);
        resp.sendRedirect(FacebookConfig.authorizationUrl(req, state));
    }
}
