package com.ecommerce.dao;

import com.ecommerce.model.CustomerOrder;
import com.ecommerce.model.DeliveryAddress;
import com.ecommerce.model.OrderItem;
import com.ecommerce.model.OrderStatus;
import com.ecommerce.model.PaymentMethod;
import com.ecommerce.model.PaymentStatus;
import com.ecommerce.model.Product;
import com.ecommerce.model.User;
import com.ecommerce.util.HibernateUtil;
import jakarta.persistence.LockModeType;
import org.hibernate.Session;
import org.hibernate.Transaction;
import org.hibernate.query.Query;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public class OrderDao {

    /** One order with its lines, only if it belongs to the user (for the confirmation page). */
    public java.util.Optional<CustomerOrder> findForUser(long orderId, long userId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("""
                            SELECT DISTINCT o FROM CustomerOrder o
                            LEFT JOIN FETCH o.items i
                            LEFT JOIN FETCH i.product
                            WHERE o.id = :id AND o.user.id = :uid""", CustomerOrder.class)
                    .setParameter("id", orderId).setParameter("uid", userId)
                    .uniqueResultOptional();
        }
    }

    /** One order with customer, lines and products (for emails and the admin). */
    public Optional<CustomerOrder> findWithDetails(long orderId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("""
                            SELECT DISTINCT o FROM CustomerOrder o
                            JOIN FETCH o.user
                            LEFT JOIN FETCH o.items i
                            LEFT JOIN FETCH i.product
                            WHERE o.id = :id""", CustomerOrder.class)
                    .setParameter("id", orderId).uniqueResultOptional();
        }
    }

    /** The user's orders, newest first, with lines (for "My Orders"). */
    public List<CustomerOrder> findByUser(long userId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("""
                            SELECT DISTINCT o FROM CustomerOrder o
                            LEFT JOIN FETCH o.items i
                            LEFT JOIN FETCH i.product
                            WHERE o.user.id = :uid
                            ORDER BY o.orderDate DESC""", CustomerOrder.class)
                    .setParameter("uid", userId).list();
        }
    }

    /** Orders between from (inclusive) and to (exclusive), optionally by status; nulls mean "no filter". */
    public List<CustomerOrder> findForReport(LocalDateTime from, LocalDateTime to, OrderStatus status) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            StringBuilder hql = new StringBuilder("""
                    SELECT DISTINCT o FROM CustomerOrder o
                    JOIN FETCH o.user
                    LEFT JOIN FETCH o.items i
                    LEFT JOIN FETCH i.product
                    WHERE 1 = 1""");
            if (from != null) hql.append(" AND o.orderDate >= :from");
            if (to != null) hql.append(" AND o.orderDate < :to");
            if (status != null) hql.append(" AND o.status = :status");
            hql.append(" ORDER BY o.orderDate DESC");

            Query<CustomerOrder> q = session.createQuery(hql.toString(), CustomerOrder.class);
            if (from != null) q.setParameter("from", from);
            if (to != null) q.setParameter("to", to);
            if (status != null) q.setParameter("status", status);
            return q.list();
        }
    }

    /**
     * Changes the order status, in one transaction with the order row locked:
     * <ul>
     *   <li>CANCELLED returns every item to stock. A cancelled order is final and cannot be reopened
     *       (its stock may already have been sold again).</li>
     *   <li>For Cash on Delivery, DELIVERED (or PAID) records the cash as received.</li>
     *   <li>Cancelling an order that was already paid flags that a refund is needed.</li>
     * </ul>
     * Online payments are only marked paid by Razorpay (see {@link #recordOnlinePayment}).
     */
    public StatusChange updateStatus(long orderId, OrderStatus newStatus) {
        return write(s -> {
            CustomerOrder o = s.find(CustomerOrder.class, orderId, LockModeType.PESSIMISTIC_WRITE);
            if (o == null) {
                return new StatusChange(false, false, 0, false, "Order #" + orderId + " was not found.");
            }
            if (o.getStatus() == newStatus) {
                return new StatusChange(true, false, 0, false, null);
            }
            if (o.getStatus() == OrderStatus.CANCELLED) {
                return new StatusChange(false, false, 0, false,
                        "Order #" + orderId + " is cancelled and its items are back in stock, so it can't be reopened. "
                                + "Ask the customer to place a new order.");
            }
            int restocked = 0;
            if (newStatus == OrderStatus.CANCELLED) {
                List<OrderItem> items = new ArrayList<>(o.getItems());
                items.sort(Comparator.comparing(i -> i.getProduct().getId())); // same lock order everywhere
                for (OrderItem item : items) {
                    Product p = s.find(Product.class, item.getProduct().getId(), LockModeType.PESSIMISTIC_WRITE);
                    p.setStockQuantity(p.getStockQuantity() + item.getQuantity());
                    restocked += item.getQuantity();
                }
            }
            o.setStatus(newStatus);
            boolean collected = false;
            if ((newStatus == OrderStatus.DELIVERED || newStatus == OrderStatus.PAID)
                    && o.getPaymentMethod() == PaymentMethod.COD && !o.isPaid()) {
                o.setPaymentStatus(PaymentStatus.PAID);
                o.setPaidAt(LocalDateTime.now());
                collected = true;
            }
            boolean refundNeeded = newStatus == OrderStatus.CANCELLED && o.isPaid();
            return new StatusChange(true, collected, restocked, refundNeeded, null);
        });
    }

    /**
     * Result of {@link #updateStatus}.
     *
     * @param updated             the status changed (or already had that value)
     * @param codPaymentCollected COD cash was just recorded as received
     * @param restockedUnits      units returned to stock by a cancellation
     * @param refundNeeded        a paid order was cancelled: refund the customer
     * @param error               why nothing changed, or null
     */
    public record StatusChange(boolean updated, boolean codPaymentCollected, int restockedUnits,
                               boolean refundNeeded, String error) {
    }

    /** What {@link #recordOnlinePayment} did. */
    public enum PaymentOutcome {
        /** Payment recorded; the order is now paid. */
        RECORDED,
        /** Already recorded earlier (duplicate callback / webhook): nothing changed. */
        ALREADY_PAID,
        /** Payment recorded, but the order had been cancelled: refund it from the Razorpay dashboard. */
        RECORDED_NEEDS_REFUND,
        /** Razorpay's amount differs from the order total: not recorded, check manually. */
        AMOUNT_MISMATCH,
        /** No such order (for this user). */
        NOT_FOUND
    }

    /** {@link PaymentOutcome} plus the order it concerns (null when not found). */
    public record PaymentResult(PaymentOutcome outcome, Long orderId) {
    }

    /**
     * Records a successful Razorpay payment, whichever way we learnt of it: the browser callback
     * (signature verified), the webhook (signature verified) or asking Razorpay (reconcile).
     * The order row is locked, so concurrent notifications for the same payment record it once.
     *
     * @param userId      only for the browser callback: the order must belong to this user; null otherwise
     * @param amountPaise amount Razorpay reports, checked against the order total; null to skip
     */
    public PaymentResult recordOnlinePayment(String razorpayOrderId, String paymentId, Long userId, Long amountPaise) {
        return write(s -> {
            CustomerOrder o = s.createQuery("SELECT o FROM CustomerOrder o WHERE o.razorpayOrderId = :r", CustomerOrder.class)
                    .setParameter("r", razorpayOrderId)
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                    .uniqueResult();
            if (o == null || (userId != null && !o.getUser().getId().equals(userId))) {
                return new PaymentResult(PaymentOutcome.NOT_FOUND, null);
            }
            if (o.isPaid()) {
                return new PaymentResult(PaymentOutcome.ALREADY_PAID, o.getId());
            }
            if (amountPaise != null && amountPaise != o.getAmountInPaise()) {
                return new PaymentResult(PaymentOutcome.AMOUNT_MISMATCH, o.getId());
            }
            // Money was received online even if the customer had meanwhile switched to COD.
            o.setPaymentMethod(PaymentMethod.ONLINE);
            o.setPaymentStatus(PaymentStatus.PAID);
            o.setRazorpayPaymentId(paymentId);
            o.setPaidAt(LocalDateTime.now());
            if (o.getStatus() == OrderStatus.CANCELLED) {
                return new PaymentResult(PaymentOutcome.RECORDED_NEEDS_REFUND, o.getId());
            }
            if (o.getStatus() == OrderStatus.PENDING) {
                o.setStatus(OrderStatus.PAID);
            }
            return new PaymentResult(PaymentOutcome.RECORDED, o.getId());
        });
    }

    /** The delivery address of the user's most recent order, to prefill checkout. */
    public Optional<DeliveryAddress> findLastAddress(long userId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("""
                            SELECT o.deliveryAddress FROM CustomerOrder o
                            WHERE o.user.id = :uid AND o.deliveryAddress.fullName IS NOT NULL
                            ORDER BY o.orderDate DESC""", DeliveryAddress.class)
                    .setParameter("uid", userId).setMaxResults(1).uniqueResultOptional();
        }
    }

    /** Stores the Razorpay order id unless one was already set (e.g. by another tab); returns the one in force. */
    public String attachRazorpayOrder(long orderId, String razorpayOrderId) {
        return write(s -> {
            s.createMutationQuery("""
                            UPDATE CustomerOrder o SET o.razorpayOrderId = :r
                            WHERE o.id = :id AND o.razorpayOrderId IS NULL""")
                    .setParameter("r", razorpayOrderId).setParameter("id", orderId).executeUpdate();
            return s.createQuery("SELECT o.razorpayOrderId FROM CustomerOrder o WHERE o.id = :id", String.class)
                    .setParameter("id", orderId).uniqueResult();
        });
    }

    /** Lets the customer pay an unpaid online order by Cash on Delivery instead. Returns true if switched. */
    public boolean switchToCashOnDelivery(long orderId, long userId) {
        return write(s -> s.createMutationQuery("""
                        UPDATE CustomerOrder o SET o.paymentMethod = :cod
                        WHERE o.id = :id AND o.user.id = :uid AND o.paymentMethod = :online
                          AND o.paymentStatus = :pending AND o.status = :statusPending""")
                .setParameter("cod", PaymentMethod.COD).setParameter("online", PaymentMethod.ONLINE)
                .setParameter("pending", PaymentStatus.PENDING).setParameter("statusPending", OrderStatus.PENDING)
                .setParameter("id", orderId).setParameter("uid", userId)
                .executeUpdate() > 0);
    }

    /** Runs work in a transaction; rolls back on failure (before the session closes). */
    private static <T> T write(Function<Session, T> work) {
        Transaction tx = null;
        Session session = HibernateUtil.getSessionFactory().openSession();
        try {
            tx = session.beginTransaction();
            T result = work.apply(session);
            tx.commit();
            return result;
        } catch (RuntimeException e) {
            if (tx != null && tx.isActive()) tx.rollback(); // session still open here
            throw e;
        } finally {
            session.close();
        }
    }
}
