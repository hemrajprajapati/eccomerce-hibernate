package com.ecommerce.controller;

import com.ecommerce.dao.OrderDao;
import com.ecommerce.dao.ProductDao;
import com.ecommerce.dao.UserDao;
import com.ecommerce.model.CustomerOrder;
import com.ecommerce.model.PaymentMethod;
import com.ecommerce.model.UserType;
import com.ecommerce.service.OrderStats;
import com.ecommerce.util.ReportRange;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

@WebServlet("/admin")
public class AdminDashboardServlet extends HttpServlet {

    private final UserDao userDao = new UserDao();
    private final OrderDao orderDao = new OrderDao();
    private final ProductDao productDao = new ProductDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("endUserCount", userDao.countByUserType(UserType.END_USER));
        req.setAttribute("adminCount", userDao.countByUserType(UserType.ADMIN));
        req.setAttribute("staffCount", userDao.countStaff());
        req.setAttribute("newUsers7d", userDao.countRegisteredSince(LocalDateTime.now().minusDays(7)));
        req.setAttribute("productCount", productDao.count());

        // Filters: date range (default today) and payment method.
        ReportRange range = ReportRange.of(req, ReportRange.Preset.TODAY);
        PaymentMethod method = PaymentMethod.parse(req.getParameter("method"));
        List<CustomerOrder> orders = orderDao.findForReport(range.getStart(), range.getEnd(), null).stream()
                .filter(o -> method == null || o.getPaymentMethod() == method)
                .toList();
        req.setAttribute("range", range);
        req.setAttribute("method", method);
        req.setAttribute("methods", PaymentMethod.values());
        req.setAttribute("stats", new OrderStats(orders));
        req.setAttribute("recentOrders", orders.stream().limit(8).toList());
        req.setAttribute("recentUsers", userDao.findRecent(5));
        req.getRequestDispatcher("/WEB-INF/views/admin/dashboard.jsp").forward(req, resp);
    }
}
