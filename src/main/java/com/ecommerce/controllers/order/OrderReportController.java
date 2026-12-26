package com.ecommerce.controllers.order;

import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.ecommerce.controllers.common.RequestReader;
import com.ecommerce.controllers.common.Responses;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.dto.order.OrderStatsResponseDto;
import com.ecommerce.dto.order.OrderStatusRequestDto;
import com.ecommerce.services.OrderService;
import com.ecommerce.models.order.OrderStatus;
import com.ecommerce.services.OrderNotifier;
import com.ecommerce.services.OrderView;
import com.ecommerce.services.ValidationException;
import com.ecommerce.util.CsvUtil;
import com.ecommerce.util.ReportRange;

/**
 * Order report. Defaults to today's orders. Filters: date range (presets or custom), quick view
 * (all / payment successful / Cash on Delivery / cancelled, each with a count) and order status.
 */
@WebServlet("/admin/reports/orders")
public class OrderReportController extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(OrderReportController.class.getName());
    private final OrderService orderService = new OrderService();
    private final OrderNotifier notifier = new OrderNotifier();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        ReportRange range = ReportRange.of(request, ReportRange.Preset.TODAY);
        OrderView view = OrderView.parse(request.getParameter("view"));
        OrderStatus status = parseStatus(request.getParameter("status"));

        List<OrderResponseDto> inRange = orderService.findForReport(range.getStart(), range.getEnd());
        List<OrderResponseDto> orders = inRange.stream()
                .filter(view::matches)
                .filter(_orderResponseDto -> status == null || _orderResponseDto.getStatus() == status)
                .toList();

        if ("csv".equals(request.getParameter("format"))) {
            writeCsv(response, orders);
            return;
        }
        OrderStatsResponseDto _orderStatsResponseDto = new OrderStatsResponseDto(orders);
        Map<String, Long> viewCounts = new OrderStatsResponseDto(inRange).getViewCounts(); // counts for the view tabs
        if (Responses.wantsJson(request)) {
            Responses.sendJson(response, HttpServletResponse.SC_OK,
                    Map.of("orders", orders, "stats", _orderStatsResponseDto, "viewCounts", viewCounts));
            return;
        }
        request.setAttribute("orders", orders);
        request.setAttribute("stats", _orderStatsResponseDto);
        request.setAttribute("viewCounts", viewCounts);
        request.setAttribute("views", OrderView.values());
        request.setAttribute("view", view);
        request.setAttribute("range", range);
        request.setAttribute("statuses", OrderStatus.values());
        request.setAttribute("status", status);
        request.getRequestDispatcher("/WEB-INF/views/admin/order-report.jsp").forward(request, response);
    }

    /** Admins can change an order's status from the report. */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        OrderStatusRequestDto _orderStatusRequestDto = RequestReader.read(request, OrderStatusRequestDto.class);
        String back = _orderStatusRequestDto.returnQuery();
        String target = "/admin/reports/orders";
        if (back != null && !back.isEmpty() && back.matches("[\\w=&%.-]*")) {
            target += "?" + back;
        }
        try {
            OrderService.StatusChange change = orderService.updateStatus(_orderStatusRequestDto);
            if (change.error() != null) {
                Responses.failed(request, response, HttpServletResponse.SC_CONFLICT, change.error(), target);
                return;
            }
            long id = _orderStatusRequestDto.orderId();
            StringBuilder _message = new StringBuilder("Order #" + id + " is now " + _orderStatusRequestDto.newStatus() + ".");
            if (change.restockedUnits() > 0) {
                _message.append(" ").append(change.restockedUnits()).append(" item(s) returned to stock.");
            }
            if (change.codPaymentCollected()) {
                _message.append(" Cash on Delivery payment recorded as received; the customer has been emailed a receipt.");
                notifier.notify(id, OrderNotifier.Event.COD_PAYMENT_COLLECTED, CartSupport.baseUrl(request));
            }
            if (change.refundNeeded()) {
                _message.append(" This order was already paid: refund the customer (online: from the Razorpay dashboard).");
            }
            if (change.refundNeeded() && !Responses.wantsJson(request)) {
                // The status did change; shown as a warning so the refund isn't overlooked.
                Responses.failed(request, response, HttpServletResponse.SC_OK, _message.toString(), target);
            } else {
                Responses.done(request, response, _message.toString(), target);
            }
        } catch (ValidationException _exception) {
            Responses.failed(request, response, HttpServletResponse.SC_BAD_REQUEST, _exception.getMessage(), target);
        } catch (RuntimeException _exception) {
            LOG.log(Level.SEVERE, "Changing an order status failed", _exception);
            Responses.failed(request, response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "The order status could not be changed. Please try again.", target);
        }
    }

    static OrderStatus parseStatus(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return OrderStatus.valueOf(value);
        } catch (IllegalArgumentException _exception) {
            return null;
        }
    }

    private static void writeCsv(HttpServletResponse response, List<OrderResponseDto> orders) throws IOException {
        PrintWriter out = CsvUtil.start(response, "order-report-" + LocalDate.now() + ".csv");
        CsvUtil.row(out, List.of("Order ID", "Date", "Customer", "Email", "Items", "Item Count", "Status", "Total",
                "Payment Method", "Payment Status", "Razorpay Payment ID", "Delivery Address"));
        for (OrderResponseDto _orderResponseDto : orders) {
            String razorpayPaymentId = "";
            if (_orderResponseDto.getRazorpayPaymentId() != null) {
                razorpayPaymentId = _orderResponseDto.getRazorpayPaymentId();
            }
            String deliveryAddress = "";
            if (_orderResponseDto.getDeliveryAddress() != null) {
                deliveryAddress = _orderResponseDto.getDeliveryAddress().getOneLine();
            }
            CsvUtil.row(out, List.of(_orderResponseDto.getId(), _orderResponseDto.getOrderDate(),
                    _orderResponseDto.getCustomerName(), _orderResponseDto.getCustomerEmail(),
                    _orderResponseDto.getItemSummary(), _orderResponseDto.getItemCount(),
                    _orderResponseDto.getStatus(), _orderResponseDto.getTotalAmount(),
                    _orderResponseDto.getPaymentMethod().getLabel(), _orderResponseDto.getPaymentStatus().getLabel(),
                    razorpayPaymentId,
                    deliveryAddress));
        }
    }
}
