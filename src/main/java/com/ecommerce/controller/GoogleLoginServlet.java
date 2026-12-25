package com.ecommerce.controller;

import com.ecommerce.model.AuthProvider;
import com.ecommerce.util.GoogleConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/** Step 1: send the user to Google's sign-in page with a CSRF state and a PKCE challenge. */
@WebServlet("/google-login")
public class GoogleLoginServlet extends HttpServlet {

    static final String VERIFIER_ATTR = "oauthPkce.GOOGLE";

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!GoogleConfig.isConfigured()) {
            OAuthSupport.fail(req, resp, "Google sign-in is not configured yet. Set GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET.");
            return;
        }
        HttpSession session = req.getSession();
        String state = OAuthSupport.newState(session, AuthProvider.GOOGLE);
        String verifier = OAuthSupport.randomToken(); // 43 chars, within PKCE's 43-128 limit
        session.setAttribute(VERIFIER_ATTR, verifier);
        resp.sendRedirect(GoogleConfig.authorizationUrl(req, state, OAuthSupport.codeChallenge(verifier)));
    }
}
