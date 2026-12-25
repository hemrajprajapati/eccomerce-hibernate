package com.ecommerce.controller;

import com.ecommerce.dao.OrderDao;
import com.ecommerce.model.CustomerOrder;
import com.ecommerce.model.PaymentMethod;
import com.ecommerce.model.PaymentStatus;
import com.ecommerce.service.OrderStats;
import com.ecommerce.util.CsvUtil;
import com.ecommerce.util.ReportRange;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.util.List;

/**
 * Payments report: successful (and pending) payments by method, defaulting to today.
 * Filters: date range, payment method (COD / online), payment status (default: successful).
 * Requires VIEW_ORDER_REPORT.
 */
@WebServlet("/admin/reports/payments")
public class PaymentReportServlet extends HttpServlet {

    private final OrderDao orderDao = new OrderDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        ReportRange range = ReportRange.of(req, ReportRange.Preset.TODAY);
        PaymentMethod method = PaymentMethod.parse(req.getParameter("method"));
        // Default to successful payments; "any" shows paid and pending.
        String statusParam = req.getParameter("paymentStatus");
        PaymentStatus payStatus = statusParam == null ? PaymentStatus.PAID
                : "PENDING".equals(statusParam) ? PaymentStatus.PENDING
                : "PAID".equals(statusParam) ? PaymentStatus.PAID : null;

        List<CustomerOrder> inRange = orderDao.findForReport(range.getStart(), range.getEnd(), null);
        List<CustomerOrder> rows = inRange.stream()
                .filter(o -> method == null || o.getPaymentMethod() == method)
                .filter(o -> payStatus == null || o.getPaymentStatus() == payStatus)
                .toList();

        if ("csv".equals(req.getParameter("format"))) {
            writeCsv(resp, rows);
            return;
        }
        req.setAttribute("payments", rows);
        req.setAttribute("stats", new OrderStats(inRange)); // the cards always show the whole range
        req.setAttribute("range", range);
        req.setAttribute("method", method);
        req.setAttribute("paymentStatus", payStatus == null ? "any" : payStatus.name());
        req.setAttribute("methods", PaymentMethod.values());
        req.getRequestDispatcher("/WEB-INF/views/admin/payment-report.jsp").forward(req, resp);
    }

    private static void writeCsv(HttpServletResponse resp, List<CustomerOrder> rows) throws IOException {
        PrintWriter out = CsvUtil.start(resp, "payment-report-" + LocalDate.now() + ".csv");
        CsvUtil.row(out, List.of("Order ID", "Order Date", "Paid At", "Customer", "Email", "Phone",
                "Payment Method", "Payment Status", "Razorpay Payment ID", "Order Status", "Amount"));
        for (CustomerOrder o : rows) {
            CsvUtil.row(out, List.of(o.getId(), o.getOrderDate(), o.getPaidAt() == null ? "" : o.getPaidAt(),
                    o.getUser().getFullName(), o.getUser().getEmail(),
                    o.getDeliveryAddress() == null ? "" : o.getDeliveryAddress().getPhone(),
                    o.getPaymentMethod().getLabel(), o.getPaymentStatus().getLabel(),
                    o.getRazorpayPaymentId() == null ? "" : o.getRazorpayPaymentId(),
                    o.getStatus(), o.getTotalAmount()));
        }
    }
}
