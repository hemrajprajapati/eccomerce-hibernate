package com.ecommerce.controller;

import com.ecommerce.dao.UserDao;
import com.ecommerce.model.AuthProvider;
import com.ecommerce.model.User;
import com.ecommerce.util.OAuthProfile;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;

/** Shared parts of "Continue with Facebook / Google": CSRF state, PKCE, and matching to a local account. */
final class OAuthSupport {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final UserDao USER_DAO = new UserDao();

    private OAuthSupport() {
    }

    /** Thrown when a sign-in must be refused; the message is shown to the user. */
    static final class Refused extends Exception {
        Refused(String message) {
            super(message);
        }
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
    static boolean consumeState(HttpServletRequest req, AuthProvider provider) {
        HttpSession session = req.getSession();
        String expected = (String) session.getAttribute(stateKey(provider));
        session.removeAttribute(stateKey(provider));
        String actual = req.getParameter("state");
        return expected != null && actual != null
                && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
    }

    /** PKCE S256 code challenge for a verifier. */
    static String codeChallenge(String verifier) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String stateKey(AuthProvider provider) {
        return "oauthState." + provider.name();
    }

    // ---------- Account matching ----------

    /**
     * Finds the local account for this provider identity:
     * 1. an account already linked to this provider ID;
     * 2. otherwise an account with the same (verified) email, which gets linked;
     * 3. otherwise a new END_USER account without a password.
     * Admin and staff accounts are never linked by email alone.
     */
    static User resolveUser(OAuthProfile profile) throws Refused {
        AuthProvider provider = profile.provider();
        Optional<User> linked = USER_DAO.findBySocialId(provider, profile.id());
        if (linked.isPresent()) {
            return linked.get();
        }

        if (profile.email() == null) {
            throw new Refused("Your " + provider.getLabel() + " account didn't share an email address. "
                    + "Please allow email access, or register with email and password.");
        }
        if (!profile.emailVerified()) {
            throw new Refused("Your " + provider.getLabel() + " email address isn't verified. "
                    + "Please verify it with " + provider.getLabel() + " first, or register with email and password.");
        }
        String email = profile.email().trim().toLowerCase();

        Optional<User> byEmail = USER_DAO.findByEmail(email);
        if (byEmail.isPresent()) {
            User existing = byEmail.get();
            if (existing.isBackOffice()) {
                // Never let a social account take over an admin or staff account by email alone.
                throw new Refused("Staff and administrator accounts must sign in with email and password.");
            }
            if (existing.getSocialId(provider) != null) {
                throw new Refused("This email is already linked to a different " + provider.getLabel() + " account.");
            }
            USER_DAO.linkSocialId(existing.getId(), provider, profile.id());
            existing.setSocialId(provider, profile.id());
            return existing;
        }

        String name = profile.name() == null || profile.name().isBlank()
                ? provider.getLabel() + " User" : profile.name().trim();
        User created = new User(name.length() > 100 ? name.substring(0, 100) : name, email, null);
        created.setAuthProvider(provider);
        created.setSocialId(provider, profile.id());
        USER_DAO.save(created);
        return created;
    }

    /** Back to the login page with an error message. */
    static void fail(HttpServletRequest req, HttpServletResponse resp, String message) throws IOException {
        req.getSession().setAttribute("flashError", message);
        resp.sendRedirect(req.getContextPath() + "/login");
    }

    /** Message for the error / error_reason parameters a provider sends back. */
    static String providerErrorMessage(HttpServletRequest req, AuthProvider provider) {
        String error = req.getParameter("error");
        String reason = req.getParameter("error_reason");
        boolean cancelled = "access_denied".equals(error) || "user_denied".equals(reason);
        return cancelled ? provider.getLabel() + " sign-in was cancelled."
                : provider.getLabel() + " sign-in failed. Please try again.";
    }
}
