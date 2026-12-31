package com.ecommerce.services;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.ecommerce.common.config.AppConfig;
import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.dto.order.DeliveryAddressResponseDto;
import com.ecommerce.dto.order.OrderItemResponseDto;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.models.auth.UserType;
import com.ecommerce.repositories.OrderRepository;
import com.ecommerce.repositories.UserRepository;
import com.ecommerce.repositories.interfaces.OrderRepositoryInterface;
import com.ecommerce.repositories.interfaces.UserRepositoryInterface;
import com.ecommerce.services.serviceInterfaces.OrderNotifierInterface;
import com.ecommerce.util.MailService;
import com.ecommerce.util.ParallelQueries;

/** {@link OrderNotifierInterface} using the repositories. */
public class OrderNotifier implements OrderNotifierInterface {

    private static final Logger LOG = Logger.getLogger(OrderNotifier.class.getName());
    private static final int TIMEOUT_SECONDS = 3;

    private final OrderRepositoryInterface orderRepository;
    private final UserRepositoryInterface userRepository;
    private final ExecutorService executor;

    public OrderNotifier() {
        this(new OrderRepository(), new UserRepository(), ParallelQueries.executor());
    }

    public OrderNotifier(OrderRepositoryInterface orderRepository, UserRepositoryInterface userRepository,
                         ExecutorService executor) {
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.executor = executor;
    }

    @Override
    public void notify(long orderId, Event event, String baseUrl) {
        try {
            CompletableFuture<Optional<OrderResponseDto>> orderFuture = CompletableFuture.supplyAsync(
                    () -> orderRepository.findWithDetails(orderId), executor);
            CompletableFuture<Set<String>> adminRecipientsFuture = CompletableFuture.supplyAsync(
                    this::adminRecipients, executor)
                    .exceptionally(_exception -> { // the customer still gets the receipt
                        LOG.log(Level.WARNING, "Could not load the admins to email about order " + orderId, _exception);
                        return Set.of();
                    });

            ParallelQueries.awaitAll(TIMEOUT_SECONDS, orderFuture, adminRecipientsFuture);

            Optional<OrderResponseDto> found = orderFuture.join();
            if (found.isEmpty()) {
                return;
            }
            OrderResponseDto _orderResponseDto = found.get();

            String receiptUrl = baseUrl + "/receipt?id=" + _orderResponseDto.getId();
            String customerTo = customerEmail(_orderResponseDto);
            String intro = switch (event) {
                case COD_ORDER_PLACED -> "Thank you for your order! Please keep " + money(_orderResponseDto.getTotalAmount())
                        + " ready to pay in cash when it is delivered.";
                case ONLINE_PAYMENT_SUCCESS -> "We have received your payment of " + money(_orderResponseDto.getTotalAmount())
                        + ". Your order is confirmed and will be shipped soon.";
                case COD_PAYMENT_COLLECTED -> "Your order has been delivered and we have received your cash payment of "
                        + money(_orderResponseDto.getTotalAmount()) + ". Thank you for shopping with us!";
            };
            MailService.sendAsync(customerTo, String.format(event.getCustomerSubject(), _orderResponseDto.getId()),
                    html(_orderResponseDto, event, "Hi " + _orderResponseDto.getCustomerName() + ",", intro,
                            receiptUrl, "View / print receipt"),
                    text(_orderResponseDto, event, intro, receiptUrl));

            String adminIntro = _orderResponseDto.getCustomerName() + " (" + _orderResponseDto.getCustomerEmail() + ") - "
                    + _orderResponseDto.getPaymentMethod().getLabel() + ", " + _orderResponseDto.getPaymentStatus().getLabel() + ".";
            String adminUrl = baseUrl + "/admin/reports/payments";
            String adminHtml = html(_orderResponseDto, event, "Hello Admin,", adminIntro, adminUrl, "Open payments report");
            String adminText = text(_orderResponseDto, event, adminIntro, adminUrl);
            for (String to : adminRecipientsFuture.join()) {
                MailService.sendAsync(to, String.format(event.getAdminSubject(), _orderResponseDto.getId()), adminHtml, adminText);
            }
        } catch (RuntimeException _exception) {
            LOG.log(Level.WARNING, "Could not prepare emails for order " + orderId, _exception);
        }
    }

    /** The email given with the delivery address, or else the account's. */
    private static String customerEmail(OrderResponseDto _orderResponseDto) {
        DeliveryAddressResponseDto _deliveryAddress = _orderResponseDto.getDeliveryAddress();

        if (_deliveryAddress != null && _deliveryAddress.getEmail() != null && !_deliveryAddress.getEmail().isBlank()) {
            return _deliveryAddress.getEmail();
        } else {
            return _orderResponseDto.getCustomerEmail();
        }
    }

    private Set<String> adminRecipients() {
        Set<String> to = new LinkedHashSet<>();
        String extra = AppConfig.get("ADMIN_NOTIFY_EMAIL", null);
        if (extra != null) {
            to.add(extra);
        }
        for (UserResponseDto _user : userRepository.findByUserType(UserType.ADMIN)) {
            if (_user.isActive()) {
                to.add(_user.getEmail());
            }
        }
        return to;
    }

    private static String text(OrderResponseDto _orderResponseDto, Event event, String intro, String link) {
        StringBuilder _builder = new StringBuilder()
                .append(event.getTitle()).append(" - ShopEase order #").append(_orderResponseDto.getId()).append("\n\n")
                .append(intro).append("\n\n");
        for (OrderItemResponseDto _orderItem : _orderResponseDto.getItems()) {
            _builder.append("  ").append(_orderItem.getProductName()).append(" x ").append(_orderItem.getQuantity())
                    .append("  ").append(money(_orderItem.getLineTotal())).append('\n');
        }
        _builder.append("\n  Subtotal: ").append(money(_orderResponseDto.getSubtotal()))
                .append("\n  GST (").append(_orderResponseDto.getTaxPercent()).append("%): ").append(money(_orderResponseDto.getTaxAmount()))
                .append("\n  Delivery: ").append(deliveryFeeText(_orderResponseDto))
                .append("\n  Total: ").append(money(_orderResponseDto.getTotalAmount()))
                .append("\n\nPayment: ").append(_orderResponseDto.getPaymentMethod().getLabel()).append(" - ")
                .append(_orderResponseDto.getPaymentStatus().getLabel());
        if (_orderResponseDto.getRazorpayPaymentId() != null) {
            _builder.append(" (payment ID ").append(_orderResponseDto.getRazorpayPaymentId()).append(')');
        }
        if (_orderResponseDto.getDeliveryAddress() != null) {
            _builder.append("\nDeliver to: ").append(_orderResponseDto.getDeliveryAddress().getOneLine());
        }
        return _builder.append("\n\n").append(link).append('\n').toString();
    }

    private static String html(OrderResponseDto _orderResponseDto, Event event, String greeting,
                               String intro, String link, String linkText) {
        StringBuilder rows = new StringBuilder();
        for (OrderItemResponseDto _orderItem : _orderResponseDto.getItems()) {
            rows.append("<tr><td style=\"padding:6px 0\">").append(esc(_orderItem.getProductName())).append(" &times; ")
                    .append(_orderItem.getQuantity()).append("</td><td style=\"padding:6px 0;text-align:right\">")
                    .append(money(_orderItem.getLineTotal())).append("</td></tr>");
        }
        String payment = esc(_orderResponseDto.getPaymentMethod().getLabel()) + " &middot; <b>"
                + esc(_orderResponseDto.getPaymentStatus().getLabel()) + "</b>";
        if (_orderResponseDto.getRazorpayPaymentId() != null) {
            payment += "<br><small>Payment ID " + esc(_orderResponseDto.getRazorpayPaymentId()) + "</small>";
        }
        String address;
        if (_orderResponseDto.getDeliveryAddress() == null) {
            address = "";
        } else {
            address = esc(_orderResponseDto.getDeliveryAddress().getOneLine());
        }
        return """
                <div style="font-family:Arial,Helvetica,sans-serif;max-width:560px;margin:auto;color:#212529">
                  <h2 style="color:#0d6efd;margin-bottom:4px">ShopEase</h2>
                  <h3 style="margin-top:0">%s &middot; Order #%d</h3>
                  <p>%s</p><p>%s</p>
                  <table style="width:100%%;border-collapse:collapse;border-top:1px solid #dee2e6">%s
                    <tr><td style="border-top:1px solid #dee2e6;padding:6px 0">Subtotal</td><td style="border-top:1px solid #dee2e6;text-align:right">%s</td></tr>
                    <tr><td>GST (%s%%)</td><td style="text-align:right">%s</td></tr>
                    <tr><td>Delivery</td><td style="text-align:right">%s</td></tr>
                    <tr><td style="padding-top:6px"><b>Total</b></td><td style="text-align:right;padding-top:6px"><b>%s</b></td></tr>
                  </table>
                  <p><b>Payment:</b> %s</p>
                  <p><b>Deliver to:</b> %s</p>
                  <p><a href="%s" style="background:#198754;color:#fff;padding:10px 16px;border-radius:6px;text-decoration:none">%s</a></p>
                  <p style="color:#6c757d;font-size:12px">This is an automated message from ShopEase.</p>
                </div>""".formatted(esc(event.getTitle()), _orderResponseDto.getId(), esc(greeting), esc(intro), rows,
                money(_orderResponseDto.getSubtotal()), _orderResponseDto.getTaxPercent().toPlainString(),
                money(_orderResponseDto.getTaxAmount()),
                deliveryFeeText(_orderResponseDto),
                money(_orderResponseDto.getTotalAmount()),
                payment, address, esc(link), esc(linkText));
    }

    private static String deliveryFeeText(OrderResponseDto _orderResponseDto) {
        if (_orderResponseDto.isFreeDelivery()) {
            return "FREE";
        } else {
            return money(_orderResponseDto.getDeliveryFee());
        }
    }

    private static String money(BigDecimal amount) {
        NumberFormat _numberFormat = NumberFormat.getNumberInstance(Locale.of("en", "IN"));
        _numberFormat.setMinimumFractionDigits(2);
        _numberFormat.setMaximumFractionDigits(2);
        return "₹" + _numberFormat.format(amount);
    }

    private static String esc(String _text) {
        if (_text == null) {
            return "";
        }
        return _text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
