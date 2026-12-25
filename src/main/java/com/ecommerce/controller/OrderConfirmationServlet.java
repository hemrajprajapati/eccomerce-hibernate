package com.ecommerce.controller;

import com.ecommerce.dao.OrderDao;
import com.ecommerce.model.User;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** /order-confirmation?id=N: shows a placed order to the user who placed it. */
@WebServlet("/order-confirmation")
public class OrderConfirmationServlet extends HttpServlet {

    private final OrderDao orderDao = new OrderDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = CartSupport.currentUser(req);
        if (user == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        long id;
        try {
            id = Long.parseLong(req.getParameter("id"));
        } catch (NumberFormatException e) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        var order = orderDao.findForUser(id, user.getId());
        if (order.isEmpty()) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND); // also hides other people's orders
            return;
        }
        if (OnlinePayments.reconcile(req, order.get())) {
            order = orderDao.findForUser(id, user.getId()); // now shows as paid
        }
        req.setAttribute("order", order.get());
        req.getRequestDispatcher("/WEB-INF/views/order-confirmation.jsp").forward(req, resp);
    }
}
