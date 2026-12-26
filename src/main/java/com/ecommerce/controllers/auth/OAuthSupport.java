package com.ecommerce.controllers.auth;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import com.ecommerce.models.auth.AuthProvider;

/** Shared parts of "Continue with Facebook / Google": CSRF state, PKCE and errors. UserService matches the account. */
final class OAuthSupport {

    private static final SecureRandom RANDOM = new SecureRandom();

    private OAuthSupport() {
    }

    // ---------- CSRF state & PKCE ----------

    static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Creates a single-use state token for this provider and stores it in the session. */
    static String newState(HttpSession session, AuthProvider provider) {
        String state = randomToken();
        session.setAttribute(stateKey(provider), state);
        return state;
    }

    /** True if the returned state matches the one stored for this provider; the stored value is consumed. */
    static boolean consumeState(HttpServletRequest request, AuthProvider provider) {
        HttpSession session = request.getSession();
        String expected = (String) session.getAttribute(stateKey(provider));
        session.removeAttribute(stateKey(provider));
        String actual = request.getParameter("state");
        return expected != null && actual != null
                && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
    }

    /** PKCE S256 code challenge for a verifier. */
    static String codeChallenge(String verifier) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException _exception) {
            throw new IllegalStateException(_exception);
        }
    }

    private static String stateKey(AuthProvider provider) {
        return "oauthState." + provider.name();
    }

    /** Back to the login page with an error message. */
    static void fail(HttpServletRequest request, HttpServletResponse response, String message) throws IOException {
        request.getSession().setAttribute("flashError", message);
        response.sendRedirect(request.getContextPath() + "/login");
    }

    /** Message for the error / error_reason parameters a provider sends back. */
    static String providerErrorMessage(HttpServletRequest request, AuthProvider provider) {
        String error = request.getParameter("error");
        String reason = request.getParameter("error_reason");
        boolean cancelled = "access_denied".equals(error) || "user_denied".equals(reason);
        if (cancelled) {
            return provider.getLabel() + " sign-in was cancelled.";
        } else {
            return provider.getLabel() + " sign-in failed. Please try again.";
        }
    }
}
