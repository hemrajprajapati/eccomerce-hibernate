package com.ecommerce.controllers.order;

import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.ecommerce.controllers.common.Responses;
import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.services.OrderService;
import com.ecommerce.services.PaymentService;
import com.ecommerce.services.serviceInterfaces.OrderServiceInterface;
import com.ecommerce.services.serviceInterfaces.PaymentServiceInterface;

/** /order-confirmation?id=N: shows a placed order to the user who placed it. */
@WebServlet("/order-confirmation")
public class OrderConfirmationController extends HttpServlet {

    private final OrderServiceInterface orderService = new OrderService();
    private final PaymentServiceInterface paymentService = new PaymentService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        UserResponseDto _user = CartSupport.currentUser(request);
        if (_user == null) {
            Responses.loginRequired(request, response, null);
            return;
        }
        long id;
        try {
            id = Long.parseLong(request.getParameter("id"));
        } catch (NumberFormatException _exception) {
            Responses.notFound(request, response);
            return;
        }
        var order = orderService.findForUser(id, _user.getId());
        if (order.isEmpty()) {
            Responses.notFound(request, response); // also hides other people's orders
            return;
        }
        if (paymentService.reconcile(order.get(), CartSupport.baseUrl(request))) {
            order = orderService.findForUser(id, _user.getId()); // now shows as paid
        }
        if (Responses.wantsJson(request)) {
            Responses.sendJson(response, HttpServletResponse.SC_OK, order.get());
            return;
        }
        request.setAttribute("order", order.get());
        request.getRequestDispatcher("/WEB-INF/views/order-confirmation.jsp").forward(request, response);
    }
}
