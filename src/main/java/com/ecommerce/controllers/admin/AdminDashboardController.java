package com.ecommerce.controllers.admin;

import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.ecommerce.controllers.common.Responses;
import com.ecommerce.dto.common.DashboardResponseDto;
import com.ecommerce.models.payment.PaymentMethod;
import com.ecommerce.services.DashboardService;
import com.ecommerce.services.serviceInterfaces.DashboardServiceInterface;
import com.ecommerce.util.ReportRange;

@WebServlet("/admin")
public class AdminDashboardController extends HttpServlet {

    private final DashboardServiceInterface dashboardService = new DashboardService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        // Filters: date range (default today) and payment method.
        ReportRange range = ReportRange.of(request, ReportRange.Preset.TODAY);
        PaymentMethod method = PaymentMethod.parse(request.getParameter("method"));
        DashboardResponseDto _dashboardResponseDto =
                dashboardService.getDashboard(range.getStart(), range.getEnd(), method);
        if (Responses.wantsJson(request)) {
            Responses.sendJson(response, HttpServletResponse.SC_OK, _dashboardResponseDto);
            return;
        }
        request.setAttribute("endUserCount", _dashboardResponseDto.getEndUserCount());
        request.setAttribute("adminCount", _dashboardResponseDto.getAdminCount());
        request.setAttribute("staffCount", _dashboardResponseDto.getStaffCount());
        request.setAttribute("newUsers7d", _dashboardResponseDto.getNewUsers7d());
        request.setAttribute("productCount", _dashboardResponseDto.getProductCount());
        request.setAttribute("stats", _dashboardResponseDto.getStats());
        request.setAttribute("recentOrders", _dashboardResponseDto.getRecentOrders());
        request.setAttribute("recentUsers", _dashboardResponseDto.getRecentUsers());
        request.setAttribute("range", range);
        request.setAttribute("method", method);
        request.setAttribute("methods", PaymentMethod.values());
        request.getRequestDispatcher("/WEB-INF/views/admin/dashboard.jsp").forward(request, response);
    }
}
