package com.ecommerce.controllers.order;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.ecommerce.controllers.common.Responses;
import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.dto.order.OrderStatsResponseDto;
import com.ecommerce.services.OrderService;
import com.ecommerce.services.serviceInterfaces.OrderServiceInterface;

/**
 * The customer's own payment history.
 * <ul>
 *   <li>/my-orders: every order with its payment method and status, and totals paid / due on delivery</li>
 *   <li>/receipt?id=N: printable payment receipt for one order (linked from the receipt email)</li>
 * </ul>
 */
@WebServlet({"/my-orders", "/receipt"})
public class CustomerOrdersController extends HttpServlet {

    private final OrderServiceInterface orderService = new OrderService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        UserResponseDto _user = CartSupport.currentUser(request);
        if (_user == null) {
            Responses.loginRequired(request, response, "Please log in to see your orders and receipts.");
            return;
        }

        if ("/receipt".equals(request.getServletPath())) {
            long id;
            try {
                id = Long.parseLong(request.getParameter("id"));
            } catch (NumberFormatException _exception) {
                Responses.notFound(request, response);
                return;
            }
            var order = orderService.findForUser(id, _user.getId()); // other users' orders: not found
            if (order.isEmpty()) {
                Responses.notFound(request, response);
                return;
            }
            if (Responses.wantsJson(request)) {
                Responses.sendJson(response, HttpServletResponse.SC_OK, order.get());
                return;
            }
            request.setAttribute("order", order.get());
            request.getRequestDispatcher("/WEB-INF/views/receipt.jsp").forward(request, response);
            return;
        }

        List<OrderResponseDto> orders = orderService.findByUser(_user.getId());
        OrderStatsResponseDto _orderStatsResponseDto = orderService.calculateStats(orders);
        if (Responses.wantsJson(request)) {
            Responses.sendJson(response, HttpServletResponse.SC_OK,
                    Map.of("orders", orders, "stats", _orderStatsResponseDto));
            return;
        }
        request.setAttribute("orders", orders);
        request.setAttribute("stats", _orderStatsResponseDto);
        request.getRequestDispatcher("/WEB-INF/views/my-orders.jsp").forward(request, response);
    }
}
