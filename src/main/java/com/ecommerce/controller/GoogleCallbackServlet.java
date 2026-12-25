package com.ecommerce.controller;

import com.ecommerce.model.AuthProvider;
import com.ecommerce.model.User;
import com.ecommerce.util.GoogleConfig;
import com.ecommerce.util.OAuthException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Step 2: Google redirects back here with ?code=...&state=... (or ?error=...). */
@WebServlet("/google-callback")
public class GoogleCallbackServlet extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(GoogleCallbackServlet.class.getName());

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String verifier = (String) req.getSession().getAttribute(GoogleLoginServlet.VERIFIER_ATTR);
        req.getSession().removeAttribute(GoogleLoginServlet.VERIFIER_ATTR); // single use

        if (!OAuthSupport.consumeState(req, AuthProvider.GOOGLE) || verifier == null) {
            OAuthSupport.fail(req, resp, "Your Google sign-in request expired or was invalid. Please try again.");
            return;
        }
        if (req.getParameter("error") != null) {
            OAuthSupport.fail(req, resp, OAuthSupport.providerErrorMessage(req, AuthProvider.GOOGLE));
            return;
        }
        String code = req.getParameter("code");
        if (code == null || code.isBlank() || !GoogleConfig.isConfigured()) {
            OAuthSupport.fail(req, resp, "Google sign-in failed. Please try again.");
            return;
        }
        try {
            User user = OAuthSupport.resolveUser(GoogleConfig.fetchProfile(code, verifier, req));
            LoginServlet.signIn(req, resp, user);
        } catch (OAuthSupport.Refused e) {
            OAuthSupport.fail(req, resp, e.getMessage());
        } catch (OAuthException e) {
            LOG.log(Level.WARNING, "Google OAuth failed", e);
            OAuthSupport.fail(req, resp, "We couldn't sign you in with Google. Please try again.");
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Google sign-in: server error", e);
            OAuthSupport.fail(req, resp, "Sign-in failed due to a server error. Please try again.");
        }
    }
}
