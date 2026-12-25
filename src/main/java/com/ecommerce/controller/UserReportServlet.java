package com.ecommerce.controller;

import com.ecommerce.dao.UserDao;
import com.ecommerce.dao.UserReportRow;
import com.ecommerce.model.UserType;
import com.ecommerce.model.User;
import com.ecommerce.util.CsvUtil;
import com.ecommerce.util.DateParams;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@WebServlet("/admin/reports/users")
public class UserReportServlet extends HttpServlet {

    private final UserDao userDao = new UserDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String search = req.getParameter("q");
        UserType userType = parseUserType(req.getParameter("userType"));
        LocalDate from = DateParams.parse(req.getParameter("from"));
        LocalDate to = DateParams.parse(req.getParameter("to"));

        List<UserReportRow> rows = userDao.findForReport(search, userType, DateParams.startOf(from), DateParams.endOf(to));

        if ("csv".equals(req.getParameter("format"))) {
            PrintWriter out = CsvUtil.start(resp, "user-report-" + LocalDate.now() + ".csv");
            CsvUtil.row(out, List.of("User ID", "Full Name", "Email", "User Type", "Registered", "Orders", "Total Spent"));
            for (UserReportRow r : rows) {
                CsvUtil.row(out, List.of(r.getId(), r.getFullName(), r.getEmail(), r.getUserType().getLabel(),
                        r.getCreatedAt(), r.getOrderCount(), r.getTotalSpent()));
            }
            return;
        }

        req.setAttribute("rows", rows);
        req.setAttribute("adminTotal", rows.stream().filter(r -> r.getUserType() == UserType.ADMIN).count());
        req.setAttribute("staffTotal", rows.stream().filter(r -> r.getUserType().isStaff()).count());
        req.setAttribute("endUserTotal", rows.stream().filter(r -> r.getUserType() == UserType.END_USER).count());
        req.setAttribute("buyers", rows.stream().filter(r -> r.getOrderCount() > 0).count());
        req.setAttribute("totalSpent", rows.stream().map(UserReportRow::getTotalSpent)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        req.setAttribute("userTypes", UserType.values());
        req.setAttribute("q", search);
        req.setAttribute("userType", userType);
        req.setAttribute("from", from);
        req.setAttribute("to", to);
        req.getRequestDispatcher("/WEB-INF/views/admin/user-report.jsp").forward(req, resp);
    }

    /** Admins can switch a user between Admin and End User (but not demote themselves). */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User me = (User) req.getSession().getAttribute("user");
        UserType newUserType = parseUserType(req.getParameter("newUserType"));
        try {
            long id = Long.parseLong(req.getParameter("userId"));
            if (newUserType == null) {
                // ignore
            } else if (id == me.getId()) {
                req.getSession().setAttribute("flash", "You cannot change your own user type.");
            } else {
                userDao.updateUserType(id, newUserType);
                if (newUserType != UserType.EMPLOYEE) {
                    userDao.setSupervisor(id, null); // only Employees have a supervisor
                }
                req.getSession().setAttribute("flash", "User #" + id + " is now " + newUserType.getLabel() + ".");
            }
        } catch (NumberFormatException ignored) {
            // invalid id: fall through to redirect
        }
        String back = req.getParameter("returnQuery");
        String query = back != null && back.matches("[\\w=&%.+-]*") ? back : "";
        resp.sendRedirect(req.getContextPath() + "/admin/reports/users" + (query.isEmpty() ? "" : "?" + query));
    }

    private static UserType parseUserType(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return UserType.valueOf(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
