package com.ecommerce.controllers.admin;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.ecommerce.controllers.common.Responses;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.dto.order.OrderStatsResponseDto;
import com.ecommerce.services.OrderService;
import com.ecommerce.services.ProductService;
import com.ecommerce.services.UserService;
import com.ecommerce.models.payment.PaymentMethod;
import com.ecommerce.models.auth.UserType;
import com.ecommerce.util.ReportRange;

@WebServlet("/admin")
public class AdminDashboardController extends HttpServlet {

    private final UserService userService = new UserService();
    private final OrderService orderService = new OrderService();
    private final ProductService productService = new ProductService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        // Filters: date range (default today) and payment method.
        ReportRange range = ReportRange.of(request, ReportRange.Preset.TODAY);
        PaymentMethod method = PaymentMethod.parse(request.getParameter("method"));
        List<OrderResponseDto> orders = orderService.findForReport(range.getStart(), range.getEnd()).stream()
                .filter(_orderResponseDto -> method == null || _orderResponseDto.getPaymentMethod() == method)
                .toList();

        Map<String, Object> dashboard = new LinkedHashMap<>();
        dashboard.put("endUserCount", userService.countByUserType(UserType.END_USER));
        dashboard.put("adminCount", userService.countByUserType(UserType.ADMIN));
        dashboard.put("staffCount", userService.countStaff());
        dashboard.put("newUsers7d", userService.countRegisteredSince(LocalDateTime.now().minusDays(7)));
        dashboard.put("productCount", productService.count());
        dashboard.put("stats", new OrderStatsResponseDto(orders));
        dashboard.put("recentOrders", orders.stream().limit(8).toList());
        dashboard.put("recentUsers", userService.findRecent(5));
        if (Responses.wantsJson(request)) {
            Responses.sendJson(response, HttpServletResponse.SC_OK, dashboard);
            return;
        }
        dashboard.forEach(request::setAttribute);
        request.setAttribute("range", range);
        request.setAttribute("method", method);
        request.setAttribute("methods", PaymentMethod.values());
        request.getRequestDispatcher("/WEB-INF/views/admin/dashboard.jsp").forward(request, response);
    }
}
