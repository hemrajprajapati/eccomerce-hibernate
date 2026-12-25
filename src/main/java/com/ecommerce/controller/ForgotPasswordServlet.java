package com.ecommerce.controller;

import com.ecommerce.dao.UserDao;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.mindrot.jbcrypt.BCrypt;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Two-step reset: (1) verify the email is registered, (2) set a new password.
 * The verified email is kept server-side in the session, not in a hidden form field.
 *
 * NOTE: for a production store, replace step 1 with an emailed, single-use, expiring token.
 */
@WebServlet("/forgot-password")
public class ForgotPasswordServlet extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(ForgotPasswordServlet.class.getName());
    private static final String VIEW = "/WEB-INF/views/forgot-password.jsp";
    private static final String RESET_EMAIL = "resetEmail";

    private final UserDao userDao = new UserDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (req.getSession(false) != null) {
            req.getSession().removeAttribute(RESET_EMAIL);
        }
        req.getRequestDispatcher(VIEW).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String step = req.getParameter("step");
        try {
            if ("reset".equals(step)) {
                handleReset(req, resp);
            } else {
                handleVerify(req, resp);
            }
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Password reset failed", e);
            req.setAttribute("error", "Something went wrong. Please try again.");
            req.getRequestDispatcher(VIEW).forward(req, resp);
        }
    }

    private void handleVerify(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String email = RegisterServlet.trim(req.getParameter("email")).toLowerCase();
        req.setAttribute("email", email);
        if (email.isEmpty()) {
            req.setAttribute("error", "Please enter your email address.");
        } else if (!userDao.emailExists(email)) {
            req.setAttribute("error", "No account is registered with this email.");
        } else {
            req.getSession().setAttribute(RESET_EMAIL, email);
            req.setAttribute("verified", true);
        }
        req.getRequestDispatcher(VIEW).forward(req, resp);
    }

    private void handleReset(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        var session = req.getSession(false);
        String email = session == null ? null : (String) session.getAttribute(RESET_EMAIL);
        if (email == null) {
            req.setAttribute("error", "Please verify your email first.");
            req.getRequestDispatcher(VIEW).forward(req, resp);
            return;
        }

        String password = req.getParameter("password") == null ? "" : req.getParameter("password");
        String confirm = req.getParameter("confirmPassword") == null ? "" : req.getParameter("confirmPassword");
        String error = null;
        if (password.length() < 6) {
            error = "Password must be at least 6 characters.";
        } else if (!password.equals(confirm)) {
            error = "Passwords do not match.";
        }
        if (error != null) {
            req.setAttribute("error", error);
            req.setAttribute("email", email);
            req.setAttribute("verified", true);
            req.getRequestDispatcher(VIEW).forward(req, resp);
            return;
        }

        userDao.updatePassword(email, BCrypt.hashpw(password, BCrypt.gensalt()));
        session.removeAttribute(RESET_EMAIL);
        session.setAttribute("flash", "Your password has been reset. Please log in.");
        resp.sendRedirect(req.getContextPath() + "/login");
    }
}
