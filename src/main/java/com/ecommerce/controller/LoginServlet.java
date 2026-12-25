package com.ecommerce.controller;

import com.ecommerce.dao.UserDao;
import com.ecommerce.model.User;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.mindrot.jbcrypt.BCrypt;

import java.io.IOException;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/login")
public class LoginServlet extends HttpServlet {

    /** Session attribute: an internal path to return to after login (set by checkout). */
    static final String AFTER_LOGIN = "afterLogin";

    private static final Logger LOG = Logger.getLogger(LoginServlet.class.getName());
    private static final String VIEW = "/WEB-INF/views/login.jsp";

    private final UserDao userDao = new UserDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.getRequestDispatcher(VIEW).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String email = RegisterServlet.trim(req.getParameter("email")).toLowerCase();
        String password = req.getParameter("password") == null ? "" : req.getParameter("password");
        req.setAttribute("email", email);

        if (email.isEmpty() || password.isEmpty()) {
            req.setAttribute("error", "Email and password are required.");
            req.getRequestDispatcher(VIEW).forward(req, resp);
            return;
        }

        try {
            Optional<User> user = userDao.findByEmail(email);
            if (user.isPresent() && !user.get().hasPassword()) {
                String via = user.get().getAuthProvider().getLabel();
                req.setAttribute("error", "This account signs in with " + via
                        + ". Please use \"Continue with " + via + "\".");
            } else if (user.isPresent() && BCrypt.checkpw(password, user.get().getPasswordHash())) {
                signIn(req, resp, user.get());
                return;
            } else {
                req.setAttribute("error", "Invalid email or password.");
            }
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Login failed", e);
            req.setAttribute("error", "Login failed due to a server error. Please try again.");
        }
        req.getRequestDispatcher(VIEW).forward(req, resp);
    }

    /** Puts the user in the session (same structure for password and Facebook login) and redirects. */
    static void signIn(HttpServletRequest req, HttpServletResponse resp, User user) throws IOException {
        HttpSession session = req.getSession();
        if (!user.isActive()) {
            session.setAttribute("flashError", "Your account has been deactivated. Please contact an administrator.");
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        req.changeSessionId(); // prevent session fixation
        session.setAttribute("user", user);

        // An anonymous visitor's cart becomes part of the user's cart.
        String guestToken = com.ecommerce.util.CartCookie.read(req);
        if (guestToken != null) {
            try {
                CartSupport.CART.mergeGuestCart(guestToken, user.getId());
            } catch (Exception e) {
                java.util.logging.Logger.getLogger(LoginServlet.class.getName())
                        .log(java.util.logging.Level.WARNING, "Could not merge guest cart", e);
            }
            com.ecommerce.util.CartCookie.clear(req, resp);
        }
        CartSupport.refreshCount(req, com.ecommerce.service.CartOwner.user(user.getId()));

        // Back to checkout if that is where they came from (only our own fixed path is ever stored).
        String after = (String) session.getAttribute(AFTER_LOGIN);
        session.removeAttribute(AFTER_LOGIN);
        if ("/checkout-summary".equals(after)) {
            resp.sendRedirect(req.getContextPath() + after);
            return;
        }
        // Admin and staff go to their first back-office page; end users go to the product listing
        String landing = user.isBackOffice() ? AdminFilter.landingPage(user) : null;
        resp.sendRedirect(req.getContextPath() + (landing != null ? landing : "/#products"));
    }
}
