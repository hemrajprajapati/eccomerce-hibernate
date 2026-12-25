package com.ecommerce.controller;

import com.ecommerce.dao.UserDao;
import com.ecommerce.model.Permission;
import com.ecommerce.model.User;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Guards the back office (/admin and below). Admins may do everything; staff
 * (Sales Manager, Technical Architect, Employee) only what their user_type permits.
 * The user is re-read from the database on every request, so a changed user type
 * or a deactivation takes effect immediately.
 */
@WebFilter("/admin/*")
public class AdminFilter extends HttpFilter {

    private final UserDao userDao = new UserDao();

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        HttpSession session = req.getSession(false);
        User sessionUser = session == null ? null : (User) session.getAttribute("user");
        if (sessionUser == null) {
            req.getSession().setAttribute("flash", "Please log in with a staff or administrator account.");
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        User user = userDao.findById(sessionUser.getId()).orElse(null);
        if (user == null || !user.isActive()) {
            session.invalidate();
            req.getSession().setAttribute("flashError", "Your account has been deactivated. Please contact an administrator.");
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        session.setAttribute("user", user); // keep the session copy current

        if (!user.isBackOffice()) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Permission needed = requiredPermission(req.getServletPath(), req.getMethod());
        if (!user.can(needed)) {
            // e.g. a staff type without dashboard access opening /admin: send them where they can go
            String landing = landingPage(user);
            if ("/admin".equals(req.getServletPath()) && landing != null && !"/admin".equals(landing)) {
                resp.sendRedirect(req.getContextPath() + landing);
            } else {
                resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            }
            return;
        }
        resp.setHeader("Cache-Control", "no-store");
        chain.doFilter(req, resp);
    }

    /** Permission each back-office URL needs. Anything not listed is admin-only (MANAGE_STAFF). */
    static Permission requiredPermission(String path, String method) {
        boolean post = "POST".equalsIgnoreCase(method);
        return switch (path) {
            case "/admin" -> Permission.VIEW_DASHBOARD;
            case "/admin/reports/orders" -> post ? Permission.UPDATE_ORDER_STATUS : Permission.VIEW_ORDER_REPORT;
            case "/admin/reports/payments" -> Permission.VIEW_ORDER_REPORT;
            case "/admin/reports/users" -> post ? Permission.MANAGE_STAFF : Permission.VIEW_USER_REPORT;
            case "/admin/staff" -> Permission.MANAGE_TEAM; // StaffServlet narrows this further for non-admins
            default -> Permission.MANAGE_STAFF; // /admin/permissions, and anything new, is admin-only
        };
    }

    /** First back-office page this user may open, or null if none. */
    static String landingPage(User user) {
        if (user.can(Permission.VIEW_DASHBOARD)) return "/admin";
        if (user.can(Permission.VIEW_ORDER_REPORT)) return "/admin/reports/orders";
        if (user.can(Permission.VIEW_USER_REPORT)) return "/admin/reports/users";
        return null;
    }
}
