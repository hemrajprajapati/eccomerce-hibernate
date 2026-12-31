package com.ecommerce.services.serviceInterfaces;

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
public interface OrderNotifierInterface {

    enum Event {
        COD_ORDER_PLACED("Order placed (Cash on Delivery)", "Your order #%d is confirmed",
                "New Cash on Delivery order #%d"),
        ONLINE_PAYMENT_SUCCESS("Payment successful", "Payment received for order #%d",
                "Payment successful: order #%d"),
        COD_PAYMENT_COLLECTED("Cash payment received", "Payment received for order #%d",
                "COD cash collected: order #%d");

        private final String title;
        private final String customerSubject;
        private final String adminSubject;

        Event(String title, String customerSubject, String adminSubject) {
            this.title = title;
            this.customerSubject = customerSubject;
            this.adminSubject = adminSubject;
        }

        public String getTitle() { return title; }
        /** With %d for the order ID. */
        public String getCustomerSubject() { return customerSubject; }
        /** With %d for the order ID. */
        public String getAdminSubject() { return adminSubject; }
    }

    /**
     * @param baseUrl the site's address, e.g. http://localhost:8081, used for links in the email
     */
    void notify(long orderId, Event event, String baseUrl);
}
