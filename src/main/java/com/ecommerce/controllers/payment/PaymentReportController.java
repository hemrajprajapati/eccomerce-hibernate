package com.ecommerce.controllers.payment;

import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDate;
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
import com.ecommerce.models.payment.PaymentMethod;
import com.ecommerce.models.payment.PaymentStatus;
import com.ecommerce.util.CsvUtil;
import com.ecommerce.util.ReportRange;

/**
 * Payments report: successful (and pending) payments by method, defaulting to today.
 * Filters: date range, payment method (COD / online), payment status (default: successful).
 * Requires VIEW_ORDER_REPORT.
 */
@WebServlet("/admin/reports/payments")
public class PaymentReportController extends HttpServlet {

    private final OrderService orderService = new OrderService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        ReportRange range = ReportRange.of(request, ReportRange.Preset.TODAY);
        PaymentMethod method = PaymentMethod.parse(request.getParameter("method"));
        // Default to successful payments; "any" shows paid and pending.
        String statusParam = request.getParameter("paymentStatus");
        PaymentStatus payStatus;
        if (statusParam == null || "PAID".equals(statusParam)) {
            payStatus = PaymentStatus.PAID;
        } else if ("PENDING".equals(statusParam)) {
            payStatus = PaymentStatus.PENDING;
        } else {
            payStatus = null;
        }

        List<OrderResponseDto> inRange = orderService.findForReport(range.getStart(), range.getEnd());
        List<OrderResponseDto> rows = inRange.stream()
                .filter(_orderResponseDto -> method == null || _orderResponseDto.getPaymentMethod() == method)
                .filter(_orderResponseDto -> payStatus == null || _orderResponseDto.getPaymentStatus() == payStatus)
                .toList();

        if ("csv".equals(request.getParameter("format"))) {
            writeCsv(response, rows);
            return;
        }
        OrderStatsResponseDto _orderStatsResponseDto = new OrderStatsResponseDto(inRange); // the cards always show the whole range
        if (Responses.wantsJson(request)) {
            Responses.sendJson(response, HttpServletResponse.SC_OK,
                    Map.of("payments", rows, "stats", _orderStatsResponseDto));
            return;
        }
        request.setAttribute("payments", rows);
        request.setAttribute("stats", _orderStatsResponseDto);
        request.setAttribute("range", range);
        request.setAttribute("method", method);
        if (payStatus == null) {
            request.setAttribute("paymentStatus", "any");
        } else {
            request.setAttribute("paymentStatus", payStatus.name());
        }
        request.setAttribute("methods", PaymentMethod.values());
        request.getRequestDispatcher("/WEB-INF/views/admin/payment-report.jsp").forward(request, response);
    }

    private static void writeCsv(HttpServletResponse response, List<OrderResponseDto> rows) throws IOException {
        PrintWriter out = CsvUtil.start(response, "payment-report-" + LocalDate.now() + ".csv");
        CsvUtil.row(out, List.of("Order ID", "Order Date", "Paid At", "Customer", "Email", "Phone",
                "Payment Method", "Payment Status", "Razorpay Payment ID", "Order Status", "Amount"));
        for (OrderResponseDto _orderResponseDto : rows) {
            Object paidAt = "";
            if (_orderResponseDto.getPaidAt() != null) {
                paidAt = _orderResponseDto.getPaidAt();
            }
            String phone = "";
            if (_orderResponseDto.getDeliveryAddress() != null) {
                phone = _orderResponseDto.getDeliveryAddress().getPhone();
            }
            String razorpayPaymentId = "";
            if (_orderResponseDto.getRazorpayPaymentId() != null) {
                razorpayPaymentId = _orderResponseDto.getRazorpayPaymentId();
            }
            CsvUtil.row(out, List.of(_orderResponseDto.getId(), _orderResponseDto.getOrderDate(),
                    paidAt,
                    _orderResponseDto.getCustomerName(), _orderResponseDto.getCustomerEmail(),
                    phone,
                    _orderResponseDto.getPaymentMethod().getLabel(), _orderResponseDto.getPaymentStatus().getLabel(),
                    razorpayPaymentId,
                    _orderResponseDto.getStatus(), _orderResponseDto.getTotalAmount()));
        }
    }
}
