package com.ecommerce.controller;

import com.ecommerce.dao.OrderDao;
import com.ecommerce.model.CustomerOrder;
import com.ecommerce.model.User;
import com.ecommerce.service.OrderStats;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * The customer's own payment history.
 * <ul>
 *   <li>/my-orders: every order with its payment method and status, and totals paid / due on delivery</li>
 *   <li>/receipt?id=N: printable payment receipt for one order (linked from the receipt email)</li>
 * </ul>
 */
@WebServlet({"/my-orders", "/receipt"})
public class CustomerOrdersServlet extends HttpServlet {

    private final OrderDao orderDao = new OrderDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = CartSupport.currentUser(req);
        if (user == null) {
            req.getSession().setAttribute("flash", "Please log in to see your orders and receipts.");
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        if ("/receipt".equals(req.getServletPath())) {
            long id;
            try {
                id = Long.parseLong(req.getParameter("id"));
            } catch (NumberFormatException e) {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            var order = orderDao.findForUser(id, user.getId()); // other users' orders: not found
            if (order.isEmpty()) {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            req.setAttribute("order", order.get());
            req.getRequestDispatcher("/WEB-INF/views/receipt.jsp").forward(req, resp);
            return;
        }

        List<CustomerOrder> orders = orderDao.findByUser(user.getId());
        req.setAttribute("orders", orders);
        req.setAttribute("stats", new OrderStats(orders));
        req.getRequestDispatcher("/WEB-INF/views/my-orders.jsp").forward(req, resp);
    }
}
