package com.ecommerce.controller;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.logging.Logger;

/**
 * CSRF protection (synchronizer token pattern).
 *
 * <p>Every session gets one random token, exposed to JSPs as {@code ${csrfToken}}. Every form that
 * POSTs must include {@code <input type="hidden" name="_csrf" value="${csrfToken}">}. A POST
 * (or any other state-changing method) whose {@code _csrf} parameter is missing or does not match
 * the session's token is rejected before it reaches a servlet. Another website cannot read the
 * token, so it cannot forge a valid form submission on a logged-in user's behalf.</p>
 *
 * <p>Registered in web.xml (not by annotation) so it runs before every other filter.
 * The token survives {@code changeSessionId()} at login and is discarded at logout with the session.</p>
 */
public class CsrfFilter extends HttpFilter {

    public static final String PARAM = "_csrf";
    public static final String ATTR = "csrfToken";

    private static final Logger LOG = Logger.getLogger(CsrfFilter.class.getName());
    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        String path = req.getServletPath();
        if (path.startsWith("/css/") || path.startsWith("/js/")) {
            chain.doFilter(req, resp);
            return;
        }
        // Server-to-server webhooks carry no session or form token; they are authenticated by their
        // own signature (see RazorpayWebhookServlet). No session is created for them.
        if (path.startsWith("/webhooks/")) {
            chain.doFilter(req, resp);
            return;
        }

        String method = req.getMethod();
        boolean safe = "GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method);

        if (!safe) {
            HttpSession session = req.getSession(false);
            String expected = session == null ? null : (String) session.getAttribute(ATTR);
            String actual = req.getParameter(PARAM);
            if (!matches(expected, actual)) {
                LOG.warning("Rejected " + method + " " + req.getRequestURI() + ": missing or invalid CSRF token");
                // Typically an expired session (stale form) or a forged cross-site request.
                // Nothing was changed; send the user somewhere safe with an explanation.
                req.getSession().setAttribute("flashError",
                        "Your session expired or the form was out of date. Please try again.");
                resp.sendRedirect(req.getContextPath() + "/");
                return;
            }
        }

        req.setAttribute(ATTR, tokenFor(req.getSession()));
        chain.doFilter(req, resp);
    }

    private static String tokenFor(HttpSession session) {
        String token = (String) session.getAttribute(ATTR);
        if (token == null) {
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            session.setAttribute(ATTR, token);
        }
        return token;
    }

    /** Constant-time comparison so the token can't be guessed byte by byte from response timing. */
    private static boolean matches(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }
}
