package com.ecommerce.service;

import com.ecommerce.dao.OrderDao;
import com.ecommerce.dao.UserDao;
import com.ecommerce.model.CustomerOrder;
import com.ecommerce.model.DeliveryAddress;
import com.ecommerce.model.OrderItem;
import com.ecommerce.model.User;
import com.ecommerce.model.UserType;
import com.ecommerce.util.MailService;
import com.ecommerce.util.OAuthSettings;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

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
    private final OrderDao orderDao = new OrderDao();
    private final UserDao userDao = new UserDao();

    /**
     * @param baseUrl the site's address, e.g. http://localhost:8081, used for links in the email
     */
    public void notify(long orderId, Event event, String baseUrl) {
        try {
            Optional<CustomerOrder> found = orderDao.findWithDetails(orderId);
            if (found.isEmpty()) return;
            CustomerOrder o = found.get();

            String receiptUrl = baseUrl + "/receipt?id=" + o.getId();
            DeliveryAddress a = o.getDeliveryAddress();
            String customerTo = a != null && a.getEmail() != null && !a.getEmail().isBlank()
                    ? a.getEmail() : o.getUser().getEmail();
            String intro = switch (event) {
                case COD_ORDER_PLACED -> "Thank you for your order! Please keep " + money(o.getTotalAmount())
                        + " ready to pay in cash when it is delivered.";
                case ONLINE_PAYMENT_SUCCESS -> "We have received your payment of " + money(o.getTotalAmount())
                        + ". Your order is confirmed and will be shipped soon.";
                case COD_PAYMENT_COLLECTED -> "Your order has been delivered and we have received your cash payment of "
                        + money(o.getTotalAmount()) + ". Thank you for shopping with us!";
            };
            MailService.sendAsync(customerTo, String.format(event.customerSubject, o.getId()),
                    html(o, event, "Hi " + o.getUser().getFullName() + ",", intro, receiptUrl, "View / print receipt"),
                    text(o, event, intro, receiptUrl));

            String adminIntro = o.getUser().getFullName() + " (" + o.getUser().getEmail() + ") - "
                    + o.getPaymentMethod().getLabel() + ", " + o.getPaymentStatus().getLabel() + ".";
            String adminUrl = baseUrl + "/admin/reports/payments";
            String adminHtml = html(o, event, "Hello Admin,", adminIntro, adminUrl, "Open payments report");
            String adminText = text(o, event, adminIntro, adminUrl);
            for (String to : adminRecipients()) {
                MailService.sendAsync(to, String.format(event.adminSubject, o.getId()), adminHtml, adminText);
            }
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Could not prepare emails for order " + orderId, e);
        }
    }

    private Set<String> adminRecipients() {
        Set<String> to = new LinkedHashSet<>();
        String extra = OAuthSettings.get("ADMIN_NOTIFY_EMAIL");
        if (extra != null) to.add(extra);
        for (User u : userDao.findByUserType(UserType.ADMIN)) {
            if (u.isActive()) to.add(u.getEmail());
        }
        return to;
    }

    private static String text(CustomerOrder o, Event event, String intro, String link) {
        StringBuilder sb = new StringBuilder()
                .append(event.title).append(" - ShopEase order #").append(o.getId()).append("\n\n")
                .append(intro).append("\n\n");
        for (OrderItem i : o.getItems()) {
            sb.append("  ").append(i.getProduct().getName()).append(" x ").append(i.getQuantity())
                    .append("  ").append(money(i.getLineTotal())).append('\n');
        }
        sb.append("\n  Subtotal: ").append(money(o.getSubtotal()))
                .append("\n  GST (").append(o.getTaxPercent()).append("%): ").append(money(o.getTaxAmount()))
                .append("\n  Delivery: ").append(o.isFreeDelivery() ? "FREE" : money(o.getDeliveryFee()))
                .append("\n  Total: ").append(money(o.getTotalAmount()))
                .append("\n\nPayment: ").append(o.getPaymentMethod().getLabel()).append(" - ")
                .append(o.getPaymentStatus().getLabel());
        if (o.getRazorpayPaymentId() != null) sb.append(" (payment ID ").append(o.getRazorpayPaymentId()).append(')');
        if (o.getDeliveryAddress() != null) sb.append("\nDeliver to: ").append(o.getDeliveryAddress().getOneLine());
        return sb.append("\n\n").append(link).append('\n').toString();
    }

    private static String html(CustomerOrder o, Event event, String greeting, String intro, String link, String linkText) {
        StringBuilder rows = new StringBuilder();
        for (OrderItem i : o.getItems()) {
            rows.append("<tr><td style=\"padding:6px 0\">").append(esc(i.getProduct().getName())).append(" &times; ")
                    .append(i.getQuantity()).append("</td><td style=\"padding:6px 0;text-align:right\">")
                    .append(money(i.getLineTotal())).append("</td></tr>");
        }
        String payment = esc(o.getPaymentMethod().getLabel()) + " &middot; <b>" + esc(o.getPaymentStatus().getLabel()) + "</b>"
                + (o.getRazorpayPaymentId() == null ? "" : "<br><small>Payment ID " + esc(o.getRazorpayPaymentId()) + "</small>");
        String address = o.getDeliveryAddress() == null ? "" : esc(o.getDeliveryAddress().getOneLine());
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
                </div>""".formatted(esc(event.title), o.getId(), esc(greeting), esc(intro), rows,
                money(o.getSubtotal()), o.getTaxPercent().toPlainString(), money(o.getTaxAmount()),
                o.isFreeDelivery() ? "FREE" : money(o.getDeliveryFee()), money(o.getTotalAmount()),
                payment, address, esc(link), esc(linkText));
    }

    private static String money(BigDecimal amount) {
        NumberFormat f = NumberFormat.getNumberInstance(Locale.of("en", "IN"));
        f.setMinimumFractionDigits(2);
        f.setMaximumFractionDigits(2);
        return "₹" + f.format(amount);
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
