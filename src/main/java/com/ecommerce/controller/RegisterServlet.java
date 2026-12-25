package com.ecommerce.controller;

import com.ecommerce.dao.UserDao;
import com.ecommerce.model.User;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.mindrot.jbcrypt.BCrypt;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

@WebServlet("/register")
public class RegisterServlet extends HttpServlet {

    static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Logger LOG = Logger.getLogger(RegisterServlet.class.getName());
    private static final String VIEW = "/WEB-INF/views/register.jsp";

    private final UserDao userDao = new UserDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.getRequestDispatcher(VIEW).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String fullName = trim(req.getParameter("fullName"));
        String email = trim(req.getParameter("email")).toLowerCase();
        String password = req.getParameter("password") == null ? "" : req.getParameter("password");
        String confirm = req.getParameter("confirmPassword") == null ? "" : req.getParameter("confirmPassword");

        req.setAttribute("fullName", fullName);
        req.setAttribute("email", email);

        String error = null;
        if (fullName.isEmpty() || email.isEmpty() || password.isEmpty()) {
            error = "All fields are required.";
        } else if (!EMAIL.matcher(email).matches()) {
            error = "Please enter a valid email address.";
        } else if (password.length() < 6) {
            error = "Password must be at least 6 characters.";
        } else if (!password.equals(confirm)) {
            error = "Passwords do not match.";
        }

        if (error == null) {
            try {
                if (userDao.emailExists(email)) {
                    error = "An account with this email already exists.";
                } else {
                    userDao.save(new User(fullName, email, BCrypt.hashpw(password, BCrypt.gensalt())));
                    req.getSession().setAttribute("flash", "Registration successful! Please log in.");
                    resp.sendRedirect(req.getContextPath() + "/login");
                    return;
                }
            } catch (RuntimeException e) {
                LOG.log(Level.SEVERE, "Registration failed", e);
                error = "Registration failed due to a server error. Please try again.";
            }
        }

        req.setAttribute("error", error);
        req.getRequestDispatcher(VIEW).forward(req, resp);
    }

    static String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
