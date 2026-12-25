package com.ecommerce.controller;

import com.ecommerce.dao.OrderDao;
import com.ecommerce.model.CustomerOrder;
import com.ecommerce.model.OrderStatus;
import com.ecommerce.util.CsvUtil;
import com.ecommerce.service.OrderNotifier;
import com.ecommerce.service.OrderStats;
import com.ecommerce.service.OrderView;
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
 * Order report. Defaults to today's orders. Filters: date range (presets or custom), quick view
 * (all / payment successful / Cash on Delivery / cancelled, each with a count) and order status.
 */
@WebServlet("/admin/reports/orders")
public class OrderReportServlet extends HttpServlet {

    private final OrderDao orderDao = new OrderDao();
    private final OrderNotifier notifier = new OrderNotifier();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        ReportRange range = ReportRange.of(req, ReportRange.Preset.TODAY);
        OrderView view = OrderView.parse(req.getParameter("view"));
        OrderStatus status = parseStatus(req.getParameter("status"));

        List<CustomerOrder> inRange = orderDao.findForReport(range.getStart(), range.getEnd(), null);
        List<CustomerOrder> orders = inRange.stream()
                .filter(view::matches)
                .filter(o -> status == null || o.getStatus() == status)
                .toList();

        if ("csv".equals(req.getParameter("format"))) {
            writeCsv(resp, orders);
            return;
        }
        req.setAttribute("orders", orders);
        req.setAttribute("stats", new OrderStats(orders));
        req.setAttribute("viewCounts", new OrderStats(inRange).getViewCounts()); // counts for the view tabs
        req.setAttribute("views", OrderView.values());
        req.setAttribute("view", view);
        req.setAttribute("range", range);
        req.setAttribute("statuses", OrderStatus.values());
        req.setAttribute("status", status);
        req.getRequestDispatcher("/WEB-INF/views/admin/order-report.jsp").forward(req, resp);
    }

    /** Admins can change an order's status from the report. */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        OrderStatus status = parseStatus(req.getParameter("newStatus"));
        try {
            long id = Long.parseLong(req.getParameter("orderId"));
            if (status != null) {
                OrderDao.StatusChange change = orderDao.updateStatus(id, status);
                if (change.error() != null) {
                    req.getSession().setAttribute("flashError", change.error());
                } else if (change.updated()) {
                    StringBuilder msg = new StringBuilder("Order #" + id + " is now " + status + ".");
                    if (change.restockedUnits() > 0) {
                        msg.append(" ").append(change.restockedUnits()).append(" item(s) returned to stock.");
                    }
                    if (change.codPaymentCollected()) {
                        msg.append(" Cash on Delivery payment recorded as received; the customer has been emailed a receipt.");
                        notifier.notify(id, OrderNotifier.Event.COD_PAYMENT_COLLECTED, CartSupport.baseUrl(req));
                    }
                    if (change.refundNeeded()) {
                        msg.append(" This order was already paid: refund the customer (online: from the Razorpay dashboard).");
                    }
                    req.getSession().setAttribute(change.refundNeeded() ? "flashError" : "flash", msg.toString());
                }
            }
        } catch (NumberFormatException ignored) {
            // invalid id: fall through to redirect
        }
        String back = req.getParameter("returnQuery");
        String query = back != null && back.matches("[\\w=&%.-]*") ? back : "";
        resp.sendRedirect(req.getContextPath() + "/admin/reports/orders" + (query.isEmpty() ? "" : "?" + query));
    }

    static OrderStatus parseStatus(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return OrderStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static void writeCsv(HttpServletResponse resp, List<CustomerOrder> orders) throws IOException {
        PrintWriter out = CsvUtil.start(resp, "order-report-" + LocalDate.now() + ".csv");
        CsvUtil.row(out, List.of("Order ID", "Date", "Customer", "Email", "Items", "Item Count", "Status", "Total",
                "Payment Method", "Payment Status", "Razorpay Payment ID", "Delivery Address"));
        for (CustomerOrder o : orders) {
            CsvUtil.row(out, List.of(o.getId(), o.getOrderDate(), o.getUser().getFullName(), o.getUser().getEmail(),
                    o.getItemSummary(), o.getItemCount(), o.getStatus(), o.getTotalAmount(),
                    o.getPaymentMethod().getLabel(), o.getPaymentStatus().getLabel(),
                    o.getRazorpayPaymentId() == null ? "" : o.getRazorpayPaymentId(),
                    o.getDeliveryAddress() == null ? "" : o.getDeliveryAddress().getOneLine()));
        }
    }
}
