package com.ecommerce.controller;

import com.ecommerce.dao.UserDao;
import com.ecommerce.model.Permission;
import com.ecommerce.model.User;
import com.ecommerce.model.UserType;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.mindrot.jbcrypt.BCrypt;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Staff management at /admin/staff (AdminFilter requires MANAGE_TEAM).
 * <ul>
 *   <li>Admin (MANAGE_STAFF): sees all staff, creates any staff type, changes user types,
 *       assigns an Employee's supervisor, deactivates / reactivates anyone.</li>
 *   <li>Sales Manager (MANAGE_TEAM only): "My Team". Creates Employees only, who get them as
 *       supervisor; sees and deactivates / reactivates only their own Employees.</li>
 * </ul>
 */
@WebServlet("/admin/staff")
public class StaffServlet extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(StaffServlet.class.getName());
    private static final String VIEW = "/WEB-INF/views/admin/staff.jsp";

    private final UserDao userDao = new UserDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        render(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User me = (User) req.getSession().getAttribute("user"); // refreshed by AdminFilter
        String action = req.getParameter("action");
        try {
            switch (action == null ? "" : action) {
                case "create" -> {
                    if (!create(req, me)) {
                        render(req, resp); // show the form again with the error and entered values
                        return;
                    }
                }
                case "type" -> changeType(req, me);
                case "supervisor" -> changeSupervisor(req, me);
                case "active" -> changeActive(req, me);
                default -> { }
            }
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Staff action failed", e);
            req.getSession().setAttribute("flashError", "That change could not be saved. Please try again.");
        }
        resp.sendRedirect(req.getContextPath() + "/admin/staff");
    }

    // ---------- actions ----------

    private boolean create(HttpServletRequest req, User me) {
        String fullName = RegisterServlet.trim(req.getParameter("fullName"));
        String email = RegisterServlet.trim(req.getParameter("email")).toLowerCase();
        String password = req.getParameter("password") == null ? "" : req.getParameter("password");
        UserType type = parseType(req.getParameter("userType"));
        req.setAttribute("fullName", fullName);
        req.setAttribute("email", email);
        req.setAttribute("selectedType", type);

        String error = null;
        if (fullName.isEmpty() || email.isEmpty() || password.isEmpty()) {
            error = "Name, email and temporary password are required.";
        } else if (fullName.length() > 100) {
            error = "Name must be 100 characters or fewer.";
        } else if (!RegisterServlet.EMAIL.matcher(email).matches()) {
            error = "Please enter a valid email address.";
        } else if (type == null || !me.getUserType().creatableTypes().contains(type)) {
            error = me.isAdmin() ? "Please choose a staff user type." : "You can only create Employees.";
        } else if (password.length() < 6) {
            error = "Temporary password must be at least 6 characters.";
        } else if (userDao.emailExists(email)) {
            error = "An account with this email already exists.";
        }

        // Supervisor: a Sales Manager always supervises the Employees they create;
        // an Admin may pick one for an Employee.
        User supervisor = null;
        if (error == null && type == UserType.EMPLOYEE) {
            if (!me.isAdmin()) {
                supervisor = me;
            } else {
                Long supId = parseId(req.getParameter("supervisorId"));
                if (supId != null) {
                    supervisor = userDao.findById(supId).filter(u -> u.getUserType() == UserType.SALES_MANAGER).orElse(null);
                    if (supervisor == null) error = "Please choose a valid Sales Manager as supervisor.";
                }
            }
        }
        if (error != null) {
            req.setAttribute("error", error);
            req.setAttribute("selectedSupervisor", parseId(req.getParameter("supervisorId")));
            return false;
        }

        User staff = new User(fullName, email, BCrypt.hashpw(password, BCrypt.gensalt()));
        staff.setUserType(type);
        staff.setSupervisor(supervisor);
        userDao.save(staff);
        req.getSession().setAttribute("flash", fullName + " was added as " + type.getLabel()
                + (supervisor != null ? " (supervisor: " + supervisor.getFullName() + ")" : "")
                + ". Share the temporary password with them securely.");
        return true;
    }

    /** Admin only: switch between staff types. Leaving EMPLOYEE clears the supervisor. */
    private void changeType(HttpServletRequest req, User me) {
        User target = editableTarget(req, me);
        UserType type = parseType(req.getParameter("userType"));
        if (target == null || type == null || !me.can(Permission.MANAGE_STAFF) || !type.isStaff()) {
            denied(req);
            return;
        }
        userDao.updateUserType(target.getId(), type);
        if (type != UserType.EMPLOYEE) {
            userDao.setSupervisor(target.getId(), null);
        }
        flash(req, target.getFullName() + " is now " + type.getLabel() + ".");
    }

    /** Admin only: assign or clear an Employee's supervisor (must be a Sales Manager). */
    private void changeSupervisor(HttpServletRequest req, User me) {
        User target = editableTarget(req, me);
        if (target == null || !me.can(Permission.MANAGE_STAFF) || target.getUserType() != UserType.EMPLOYEE) {
            denied(req);
            return;
        }
        Long supId = parseId(req.getParameter("supervisorId"));
        User sup = supId == null ? null
                : userDao.findById(supId).filter(u -> u.getUserType() == UserType.SALES_MANAGER).orElse(null);
        if (supId != null && sup == null) {
            denied(req);
            return;
        }
        userDao.setSupervisor(target.getId(), supId);
        flash(req, target.getFullName() + (sup == null ? " has no supervisor now." : " now reports to " + sup.getFullName() + "."));
    }

    private void changeActive(HttpServletRequest req, User me) {
        User target = editableTarget(req, me);
        if (target == null) {
            denied(req);
            return;
        }
        boolean active = "true".equals(req.getParameter("active"));
        userDao.setActive(target.getId(), active);
        flash(req, target.getFullName() + (active ? " was reactivated." : " was deactivated and can no longer sign in."));
    }

    // ---------- helpers ----------

    /**
     * The staff member named by userId, if this user may manage them:
     * Admin: any staff account. Sales Manager: only Employees they supervise. Never yourself.
     */
    private User editableTarget(HttpServletRequest req, User me) {
        Long id = parseId(req.getParameter("userId"));
        if (id == null || id.equals(me.getId())) return null;
        User target = userDao.findById(id).orElse(null);
        if (target == null || !target.isStaff()) return null;
        if (me.can(Permission.MANAGE_STAFF)) return target;
        boolean ownEmployee = target.getUserType() == UserType.EMPLOYEE
                && Objects.equals(userDao.findSupervisorId(id), me.getId());
        return ownEmployee ? target : null;
    }

    private void render(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User me = (User) req.getSession().getAttribute("user");
        boolean admin = me.can(Permission.MANAGE_STAFF);
        List<User> staff = admin ? userDao.findStaff() : userDao.findTeam(me.getId());
        req.setAttribute("staff", staff);
        req.setAttribute("isStaffAdmin", admin);
        req.setAttribute("creatableTypes", me.getUserType().creatableTypes());
        req.setAttribute("staffTypes", UserType.staffTypes());
        req.setAttribute("salesManagers", admin ? userDao.findByUserType(UserType.SALES_MANAGER) : List.of());
        req.getRequestDispatcher(VIEW).forward(req, resp);
    }

    private static void flash(HttpServletRequest req, String msg) {
        req.getSession().setAttribute("flash", msg);
    }

    private static void denied(HttpServletRequest req) {
        req.getSession().setAttribute("flashError", "You are not allowed to make that change.");
    }

    private static Long parseId(String v) {
        try {
            return v == null || v.isBlank() ? null : Long.parseLong(v);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static UserType parseType(String value) {
        try {
            return value == null ? null : UserType.valueOf(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
