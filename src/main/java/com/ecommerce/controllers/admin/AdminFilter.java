package com.ecommerce.controllers.admin;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import com.ecommerce.controllers.common.Responses;
import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.models.auth.Permission;
import com.ecommerce.services.AccountDisabledException;
import com.ecommerce.services.UserService;
import com.ecommerce.services.serviceInterfaces.UserServiceInterface;

/**
 * Guards the back office (/admin and below). Admins may do everything; staff
 * (Sales Manager, Technical Architect, Employee) only what their user_type permits.
 * The user is re-read from the database on every request, so a changed user type
 * or a deactivation takes effect immediately.
 */
@WebFilter("/admin/*")
public class AdminFilter extends HttpFilter {

    private final UserServiceInterface userService = new UserService();

    @Override
    protected void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpSession session = request.getSession(false);
        UserResponseDto sessionUser;
        if (session == null) {
            sessionUser = null;
        } else {
            sessionUser = (UserResponseDto) session.getAttribute("user");
        }
        if (sessionUser == null) {
            Responses.loginRequired(request, response, "Please log in with a staff or administrator account.");
            return;
        }

        UserResponseDto _user = userService.findActiveById(sessionUser.getId()).orElse(null);
        if (_user == null) {
            session.invalidate();
            Responses.failed(request, response, HttpServletResponse.SC_FORBIDDEN,
                    AccountDisabledException.MESSAGE, "/login");
            return;
        }
        session.setAttribute("user", _user); // keep the session copy current

        if (!_user.isBackOffice()) {
            forbidden(request, response);
            return;
        }

        Permission needed = requiredPermission(request.getServletPath(), request.getMethod());
        if (!_user.can(needed)) {
            // e.g. a staff type without dashboard access opening /admin: send them where they can go
            String landing = landingPage(_user);
            if (!Responses.wantsJson(request) && "/admin".equals(request.getServletPath()) && landing != null && !"/admin".equals(landing)) {
                response.sendRedirect(request.getContextPath() + landing);
            } else {
                forbidden(request, response);
            }
            return;
        }
        response.setHeader("Cache-Control", "no-store");
        chain.doFilter(request, response);
    }

    private static void forbidden(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Responses.error(request, response, HttpServletResponse.SC_FORBIDDEN, "You are not allowed to do that.");
    }

    /** Permission each back-office URL needs. Anything not listed is admin-only (MANAGE_STAFF). */
    static Permission requiredPermission(String path, String method) {
        boolean post = "POST".equalsIgnoreCase(method);
        return switch (path) {
            case "/admin" -> Permission.VIEW_DASHBOARD;
            case "/admin/reports/orders" -> {
                if (post) {
                    yield Permission.UPDATE_ORDER_STATUS;
                } else {
                    yield Permission.VIEW_ORDER_REPORT;
                }
            }
            case "/admin/reports/payments" -> Permission.VIEW_ORDER_REPORT;
            case "/admin/reports/users" -> {
                if (post) {
                    yield Permission.MANAGE_STAFF;
                } else {
                    yield Permission.VIEW_USER_REPORT;
                }
            }
            case "/admin/staff" -> Permission.MANAGE_TEAM; // StaffController narrows this further for non-admins
            default -> Permission.MANAGE_STAFF; // /admin/permissions, and anything new, is admin-only
        };
    }

    /** First back-office page this user may open, or null if none. */
    public static String landingPage(UserResponseDto _user) {
        if (_user.can(Permission.VIEW_DASHBOARD)) {
            return "/admin";
        }
        if (_user.can(Permission.VIEW_ORDER_REPORT)) {
            return "/admin/reports/orders";
        }
        if (_user.can(Permission.VIEW_USER_REPORT)) {
            return "/admin/reports/users";
        }
        return null;
    }
}
