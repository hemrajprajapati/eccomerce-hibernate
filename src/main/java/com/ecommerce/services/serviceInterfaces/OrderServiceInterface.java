package com.ecommerce.services.serviceInterfaces;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.dto.order.CheckoutDetailsResponseDto;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.dto.order.OrderStatsResponseDto;
import com.ecommerce.dto.order.OrderStatusRequestDto;
import com.ecommerce.models.order.OrderStatus;
import com.ecommerce.models.payment.PaymentMethod;
import com.ecommerce.models.payment.PaymentStatus;
import com.ecommerce.services.OrderView;
import com.ecommerce.services.ValidationException;

/** Placed orders: looking them up, changing their status and recording payments. {@link CartServiceInterface} places them. */
public interface OrderServiceInterface {

    /** One order with its lines, only if it belongs to the user. */
    Optional<OrderResponseDto> findForUser(long orderId, long userId);

    /** The user's orders, newest first, with lines. */
    List<OrderResponseDto> findByUser(long userId);

    /** Orders between from (inclusive) and to (exclusive), newest first; nulls mean "no filter". */
    List<OrderResponseDto> findForReport(LocalDateTime from, LocalDateTime to);

    /** The orders in this quick view and, unless null, with this status. */
    List<OrderResponseDto> filterByView(List<OrderResponseDto> orders, OrderView view, OrderStatus status);

    /** The orders with this payment method and payment status; null means any. */
    List<OrderResponseDto> filterByPayment(List<OrderResponseDto> orders, PaymentMethod method,
            PaymentStatus paymentStatus);

    /** Totals over these orders, for report and dashboard cards. Cancelled orders never count as revenue. */
    OrderStatsResponseDto calculateStats(List<OrderResponseDto> orders);

    /** What to prefill at checkout: the address of the user's last order (or else name and email) and verified phone. */
    CheckoutDetailsResponseDto findCheckoutDetails(UserResponseDto _user);

    /** True if the order's total is within the current Cash on Delivery limit. */
    boolean isCodAllowed(OrderResponseDto _orderResponseDto);

    /**
     * Changes the order status, in one transaction with the order row locked:
     * <ul>
     *   <li>CANCELLED returns every item to stock. A cancelled order is final and cannot be reopened
     *       (its stock may already have been sold again).</li>
     *   <li>For Cash on Delivery, DELIVERED (or PAID) records the cash as received.</li>
     *   <li>Cancelling an order that was already paid flags that a refund is needed.</li>
     * </ul>
     * Online payments are only marked paid by Razorpay (see {@link #recordOnlinePayment}).
     * When cash is recorded as received, the customer and the admins are emailed.
     *
     * @param baseUrl the site's address, for links in the emails
     */
    StatusChange updateStatus(OrderStatusRequestDto _orderStatusRequestDto, String baseUrl)
            throws ValidationException;

    /**
     * Result of {@link #updateStatus}.
     *
     * @param updated             the status changed (or already had that value)
     * @param codPaymentCollected COD cash was just recorded as received
     * @param restockedUnits      units returned to stock by a cancellation
     * @param refundNeeded        a paid order was cancelled: refund the customer
     * @param error               why nothing changed, or null
     */
    record StatusChange(boolean updated, boolean codPaymentCollected, int restockedUnits,
                        boolean refundNeeded, String error) {
    }

    /** What {@link #recordOnlinePayment} did. */
    enum PaymentOutcome {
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
    record PaymentResult(PaymentOutcome outcome, Long orderId) {
    }

    /**
     * Records a successful Razorpay payment, whichever way we learnt of it: the browser callback
     * (signature verified), the webhook (signature verified) or asking Razorpay (reconcile).
     * The order row is locked, so concurrent notifications for the same payment record it once.
     *
     * @param userId      only for the browser callback: the order must belong to this user; null otherwise
     * @param amountPaise amount Razorpay reports, checked against the order total; null to skip
     */
    PaymentResult recordOnlinePayment(String razorpayOrderId, String paymentId, Long userId, Long amountPaise);

    /** Stores the Razorpay order id unless one was already set (e.g. by another tab); returns the one in force. */
    String attachRazorpayOrder(long orderId, String razorpayOrderId);

    /** Lets the customer pay an unpaid online order by Cash on Delivery instead. Returns true if switched. */
    boolean switchToCashOnDelivery(long orderId, long userId);
}
