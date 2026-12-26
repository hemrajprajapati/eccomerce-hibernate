package com.ecommerce.services;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.ecommerce.common.config.AppConfig;
import com.ecommerce.models.order.CustomerOrder;
import com.ecommerce.models.order.DeliveryAddress;
import com.ecommerce.models.order.OrderItem;
import com.ecommerce.models.auth.User;
import com.ecommerce.models.auth.UserType;
import com.ecommerce.repositories.OrderRepositoryImpl;
import com.ecommerce.repositories.UserRepositoryImpl;
import com.ecommerce.repositories.interfaces.OrderRepository;
import com.ecommerce.repositories.interfaces.UserRepository;
import com.ecommerce.util.MailService;

/**
 * Emails sent when money is involved:
 * <ul>
 *   <li>{@link Event#COD_ORDER_PLACED}: order confirmation for Cash on Delivery (payment due on delivery)</li>
 *   <li>{@link Event#ONLINE_PAYMENT_SUCCESS}: Razorpay payment verified</li>
 *   <li>{@link Event#COD_PAYMENT_COLLECTED}: Cash on Delivery order marked delivered, cash received</li>
 * </ul>
 * Each sends a receipt to the customer and a notice to every active admin (plus ADMIN_NOTIFY_EMAIL, if set).
 * Mail goes out in the background; a mail failure never affects the order.
 */
public class OrderNotifier {

    public enum Event {
        COD_ORDER_PLACED("Order placed (Cash on Delivery)", "Your order #%d is confirmed",
                "New Cash on Delivery order #%d"),
        ONLINE_PAYMENT_SUCCESS("Payment successful", "Payment received for order #%d",
                "Payment successful: order #%d"),
        COD_PAYMENT_COLLECTED("Cash payment received", "Payment received for order #%d",
                "COD cash collected: order #%d");

        final String title;
        final String customerSubject;
        final String adminSubject;

        Event(String title, String customerSubject, String adminSubject) {
            this.title = title;
            this.customerSubject = customerSubject;
            this.adminSubject = adminSubject;
        }
    }

    private static final Logger LOG = Logger.getLogger(OrderNotifier.class.getName());
    private final OrderRepository orderRepository = new OrderRepositoryImpl();
    private final UserRepository userRepository = new UserRepositoryImpl();

    /**
     * @param baseUrl the site's address, e.g. http://localhost:8081, used for links in the email
     */
    public void notify(long orderId, Event event, String baseUrl) {
        try {
            Optional<CustomerOrder> found = orderRepository.findWithDetails(orderId);
            if (found.isEmpty()) {
                return;
            }
            CustomerOrder _customerOrder = found.get();

            String receiptUrl = baseUrl + "/receipt?id=" + _customerOrder.getId();
            String customerTo = customerEmail(_customerOrder);
            String intro = switch (event) {
                case COD_ORDER_PLACED -> "Thank you for your order! Please keep " + money(_customerOrder.getTotalAmount())
                        + " ready to pay in cash when it is delivered.";
                case ONLINE_PAYMENT_SUCCESS -> "We have received your payment of " + money(_customerOrder.getTotalAmount())
                        + ". Your order is confirmed and will be shipped soon.";
                case COD_PAYMENT_COLLECTED -> "Your order has been delivered and we have received your cash payment of "
                        + money(_customerOrder.getTotalAmount()) + ". Thank you for shopping with us!";
            };
            MailService.sendAsync(customerTo, String.format(event.customerSubject, _customerOrder.getId()),
                    html(_customerOrder, event, "Hi " + _customerOrder.getUser().getFullName() + ",", intro,
                            receiptUrl, "View / print receipt"),
                    text(_customerOrder, event, intro, receiptUrl));

            String adminIntro = _customerOrder.getUser().getFullName() + " (" + _customerOrder.getUser().getEmail() + ") - "
                    + _customerOrder.getPaymentMethod().getLabel() + ", " + _customerOrder.getPaymentStatus().getLabel() + ".";
            String adminUrl = baseUrl + "/admin/reports/payments";
            String adminHtml = html(_customerOrder, event, "Hello Admin,", adminIntro, adminUrl, "Open payments report");
            String adminText = text(_customerOrder, event, adminIntro, adminUrl);
            for (String to : adminRecipients()) {
                MailService.sendAsync(to, String.format(event.adminSubject, _customerOrder.getId()), adminHtml, adminText);
            }
        } catch (RuntimeException _exception) {
            LOG.log(Level.WARNING, "Could not prepare emails for order " + orderId, _exception);
        }
    }

    /** The email given with the delivery address, or else the account's. */
    private static String customerEmail(CustomerOrder _customerOrder) {
        DeliveryAddress _deliveryAddress = _customerOrder.getDeliveryAddress();

        if (_deliveryAddress != null && _deliveryAddress.getEmail() != null && !_deliveryAddress.getEmail().isBlank()) {
            return _deliveryAddress.getEmail();
        } else {
            return _customerOrder.getUser().getEmail();
        }
    }

    private Set<String> adminRecipients() {
        Set<String> to = new LinkedHashSet<>();
        String extra = AppConfig.get("ADMIN_NOTIFY_EMAIL", null);
        if (extra != null) {
            to.add(extra);
        }
        for (User _user : userRepository.findByUserType(UserType.ADMIN)) {
            if (_user.isActive()) {
                to.add(_user.getEmail());
            }
        }
        return to;
    }

    private static String text(CustomerOrder _customerOrder, Event event, String intro, String link) {
        StringBuilder _builder = new StringBuilder()
                .append(event.title).append(" - ShopEase order #").append(_customerOrder.getId()).append("\n\n")
                .append(intro).append("\n\n");
        for (OrderItem _orderItem : _customerOrder.getItems()) {
            _builder.append("  ").append(_orderItem.getProduct().getName()).append(" x ").append(_orderItem.getQuantity())
                    .append("  ").append(money(_orderItem.getLineTotal())).append('\n');
        }
        _builder.append("\n  Subtotal: ").append(money(_customerOrder.getSubtotal()))
                .append("\n  GST (").append(_customerOrder.getTaxPercent()).append("%): ").append(money(_customerOrder.getTaxAmount()))
                .append("\n  Delivery: ").append(deliveryFeeText(_customerOrder))
                .append("\n  Total: ").append(money(_customerOrder.getTotalAmount()))
                .append("\n\nPayment: ").append(_customerOrder.getPaymentMethod().getLabel()).append(" - ")
                .append(_customerOrder.getPaymentStatus().getLabel());
        if (_customerOrder.getRazorpayPaymentId() != null) {
            _builder.append(" (payment ID ").append(_customerOrder.getRazorpayPaymentId()).append(')');
        }
        if (_customerOrder.getDeliveryAddress() != null) {
            _builder.append("\nDeliver to: ").append(_customerOrder.getDeliveryAddress().getOneLine());
        }
        return _builder.append("\n\n").append(link).append('\n').toString();
    }

    private static String html(CustomerOrder _customerOrder, Event event, String greeting,
                               String intro, String link, String linkText) {
        StringBuilder rows = new StringBuilder();
        for (OrderItem _orderItem : _customerOrder.getItems()) {
            rows.append("<tr><td style=\"padding:6px 0\">").append(esc(_orderItem.getProduct().getName())).append(" &times; ")
                    .append(_orderItem.getQuantity()).append("</td><td style=\"padding:6px 0;text-align:right\">")
                    .append(money(_orderItem.getLineTotal())).append("</td></tr>");
        }
        String payment = esc(_customerOrder.getPaymentMethod().getLabel()) + " &middot; <b>"
                + esc(_customerOrder.getPaymentStatus().getLabel()) + "</b>";
        if (_customerOrder.getRazorpayPaymentId() != null) {
            payment += "<br><small>Payment ID " + esc(_customerOrder.getRazorpayPaymentId()) + "</small>";
        }
        String address;
        if (_customerOrder.getDeliveryAddress() == null) {
            address = "";
        } else {
            address = esc(_customerOrder.getDeliveryAddress().getOneLine());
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
                </div>""".formatted(esc(event.title), _customerOrder.getId(), esc(greeting), esc(intro), rows,
                money(_customerOrder.getSubtotal()), _customerOrder.getTaxPercent().toPlainString(),
                money(_customerOrder.getTaxAmount()),
                deliveryFeeText(_customerOrder),
                money(_customerOrder.getTotalAmount()),
                payment, address, esc(link), esc(linkText));
    }

    private static String deliveryFeeText(CustomerOrder _customerOrder) {
        if (_customerOrder.isFreeDelivery()) {
            return "FREE";
        } else {
            return money(_customerOrder.getDeliveryFee());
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
