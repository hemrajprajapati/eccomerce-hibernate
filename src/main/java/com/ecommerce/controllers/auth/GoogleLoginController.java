package com.ecommerce.controllers.auth;

import java.io.IOException;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import com.ecommerce.models.auth.AuthProvider;
import com.ecommerce.util.GoogleConfig;

/** Step 1: send the user to Google's sign-in page with a CSRF state and a PKCE challenge. */
@WebServlet("/google-login")
public class GoogleLoginController extends HttpServlet {

    static final String VERIFIER_ATTR = "oauthPkce.GOOGLE";

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!GoogleConfig.isConfigured()) {
            OAuthSupport.fail(request, response, "Google sign-in is not configured yet. Set GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET.");
            return;
        }
        HttpSession session = request.getSession();
        String state = OAuthSupport.newState(session, AuthProvider.GOOGLE);
        String verifier = OAuthSupport.randomToken(); // 43 chars, within PKCE's 43-128 limit
        session.setAttribute(VERIFIER_ATTR, verifier);
        response.sendRedirect(GoogleConfig.authorizationUrl(request, state, OAuthSupport.codeChallenge(verifier)));
    }
}
