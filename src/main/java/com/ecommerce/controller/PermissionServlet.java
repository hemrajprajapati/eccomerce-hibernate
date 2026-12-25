package com.ecommerce.controller;

import com.ecommerce.dao.PermissionDao;
import com.ecommerce.model.Permission;
import com.ecommerce.model.UserType;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Admin-only page (AdminFilter: MANAGE_STAFF) to choose which permissions each staff user type has.
 * Checkbox values look like "SALES_MANAGER:VIEW_DASHBOARD".
 */
@WebServlet("/admin/permissions")
public class PermissionServlet extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(PermissionServlet.class.getName());
    private final PermissionDao permissionDao = new PermissionDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("staffTypes", UserType.staffTypes());
        req.setAttribute("permissions", Permission.values());
        req.getRequestDispatcher("/WEB-INF/views/admin/permissions.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            if ("reset".equals(req.getParameter("action"))) {
                permissionDao.save(PermissionDao.defaults());
                req.getSession().setAttribute("flash", "Permissions were reset to the defaults.");
            } else {
                permissionDao.save(parse(req.getParameterValues("grant")));
                req.getSession().setAttribute("flash", "Permissions saved. They apply immediately to everyone.");
            }
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Saving permissions failed", e);
            req.getSession().setAttribute("flashError", "Permissions could not be saved. Please try again.");
        }
        resp.sendRedirect(req.getContextPath() + "/admin/permissions");
    }

    private static Map<UserType, Set<Permission>> parse(String[] grants) {
        Map<UserType, Set<Permission>> m = new EnumMap<>(UserType.class);
        for (UserType t : UserType.staffTypes()) m.put(t, EnumSet.noneOf(Permission.class));
        if (grants == null) return m;
        for (String g : grants) {
            int i = g.indexOf(':');
            if (i < 0) continue;
            try {
                UserType t = UserType.valueOf(g.substring(0, i));
                Permission p = Permission.valueOf(g.substring(i + 1));
                if (t.isStaff() && p != Permission.MANAGE_STAFF) m.get(t).add(p);
            } catch (IllegalArgumentException ignored) {
                // unknown value: skip
            }
        }
        return m;
    }
}
