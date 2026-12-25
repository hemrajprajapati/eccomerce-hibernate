package com.ecommerce.controller;

import com.ecommerce.model.AuthProvider;
import com.ecommerce.model.User;
import com.ecommerce.util.FacebookConfig;
import com.ecommerce.util.OAuthException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Step 2: Facebook redirects back here with ?code=...&state=... (or ?error=...). */
@WebServlet("/facebook-callback")
public class FacebookCallbackServlet extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(FacebookCallbackServlet.class.getName());

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!OAuthSupport.consumeState(req, AuthProvider.FACEBOOK)) {
            OAuthSupport.fail(req, resp, "Your Facebook login request expired or was invalid. Please try again.");
            return;
        }
        if (req.getParameter("error") != null) {
            OAuthSupport.fail(req, resp, OAuthSupport.providerErrorMessage(req, AuthProvider.FACEBOOK));
            return;
        }
        String code = req.getParameter("code");
        if (code == null || code.isBlank() || !FacebookConfig.isConfigured()) {
            OAuthSupport.fail(req, resp, "Facebook login failed. Please try again.");
            return;
        }
        try {
            User user = OAuthSupport.resolveUser(FacebookConfig.fetchProfile(code, req));
            LoginServlet.signIn(req, resp, user);
        } catch (OAuthSupport.Refused e) {
            OAuthSupport.fail(req, resp, e.getMessage());
        } catch (OAuthException e) {
            LOG.log(Level.WARNING, "Facebook OAuth failed", e);
            OAuthSupport.fail(req, resp, "We couldn't sign you in with Facebook. Please try again.");
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Facebook sign-in: server error", e);
            OAuthSupport.fail(req, resp, "Sign-in failed due to a server error. Please try again.");
        }
    }
}
