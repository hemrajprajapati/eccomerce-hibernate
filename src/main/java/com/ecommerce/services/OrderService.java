package com.ecommerce.services;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.dto.order.DeliveryAddressResponseDto;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.dto.order.OrderStatusRequestDto;
import com.ecommerce.models.order.CustomerOrder;
import com.ecommerce.models.order.DeliveryAddress;
import com.ecommerce.models.order.OrderItem;
import com.ecommerce.models.order.OrderStatus;
import com.ecommerce.models.payment.PaymentMethod;
import com.ecommerce.models.payment.PaymentStatus;
import com.ecommerce.models.product.Product;
import com.ecommerce.repositories.OrderRepositoryImpl;
import com.ecommerce.repositories.ProductRepositoryImpl;
import com.ecommerce.repositories.interfaces.OrderRepository;
import com.ecommerce.repositories.interfaces.ProductRepository;
import com.ecommerce.util.PricingConfig;
import com.ecommerce.util.Transactions;

/** Placed orders: looking them up, changing their status and recording payments. {@link CartService} places them. */
public class OrderService {

    private final OrderRepository orderRepository = new OrderRepositoryImpl();
    private final ProductRepository productRepository = new ProductRepositoryImpl();

    /** One order with its lines, only if it belongs to the user. */
    public Optional<OrderResponseDto> findForUser(long orderId, long userId) {
        return orderRepository.findForUser(orderId, userId).map(OrderResponseDto::fromEntity);
    }

    /** The user's orders, newest first, with lines. */
    public List<OrderResponseDto> findByUser(long userId) {
        return orderRepository.findByUser(userId).stream().map(OrderResponseDto::fromEntity).toList();
    }

    /** Orders between from (inclusive) and to (exclusive), newest first; nulls mean "no filter". */
    public List<OrderResponseDto> findForReport(LocalDateTime from, LocalDateTime to) {
        return orderRepository.findForReport(from, to).stream().map(OrderResponseDto::fromEntity).toList();
    }

    /** What to prefill at checkout: the address of the user's last order, or else their name and email. */
    public DeliveryAddressResponseDto findCheckoutAddress(UserResponseDto _user) {
        DeliveryAddress _lastAddress = orderRepository.findLastAddress(_user.getId()).orElse(null);
        if (_lastAddress == null) {
            _lastAddress = new DeliveryAddress(_user.getFullName(), "", _user.getEmail(), "", "", "");
        } else if (_lastAddress.getEmail() == null || _lastAddress.getEmail().isBlank()) {
            _lastAddress = new DeliveryAddress(_lastAddress.getFullName(), _lastAddress.getPhone(), _user.getEmail(),
                    _lastAddress.getAddressLine(), _lastAddress.getCity(), _lastAddress.getPincode());
        }
        return DeliveryAddressResponseDto.fromEntity(_lastAddress);
    }

    /** True if the order's total is within the current Cash on Delivery limit. */
    public boolean isCodAllowed(OrderResponseDto _orderResponseDto) {
        return _orderResponseDto.getTotalAmount().compareTo(PricingConfig.current().getCodMaxAmount()) <= 0;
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
    public StatusChange updateStatus(OrderStatusRequestDto _orderStatusRequestDto) throws ValidationException {
        if (_orderStatusRequestDto.orderId() == null || _orderStatusRequestDto.newStatus() == null) {
            throw new ValidationException("Please choose an order and a valid status.");
        }
        long orderId = _orderStatusRequestDto.orderId();
        OrderStatus newStatus = _orderStatusRequestDto.newStatus();
        return Transactions.run(() -> {
            CustomerOrder _customerOrder = orderRepository.findByIdForUpdate(orderId).orElse(null);
            if (_customerOrder == null) {
                return new StatusChange(false, false, 0, false, "Order #" + orderId + " was not found.");
            }
            if (_customerOrder.getStatus() == newStatus) {
                return new StatusChange(true, false, 0, false, null);
            }
            if (_customerOrder.getStatus() == OrderStatus.CANCELLED) {
                return new StatusChange(false, false, 0, false,
                        "Order #" + orderId + " is cancelled and its items are back in stock, so it can't be reopened. "
                                + "Ask the customer to place a new order.");
            }
            int restocked = 0;
            if (newStatus == OrderStatus.CANCELLED) {
                List<OrderItem> items = new ArrayList<>(_customerOrder.getItems());
                items.sort(Comparator.comparing(_orderItem -> _orderItem.getProduct().getId())); // same lock order everywhere
                for (OrderItem item : items) {
                    Product _product = productRepository.findByIdForUpdate(item.getProduct().getId()).orElseThrow();
                    _product.setStockQuantity(_product.getStockQuantity() + item.getQuantity());
                    restocked += item.getQuantity();
                }
            }
            _customerOrder.setStatus(newStatus);
            boolean collected = false;
            if ((newStatus == OrderStatus.DELIVERED || newStatus == OrderStatus.PAID)
                    && _customerOrder.getPaymentMethod() == PaymentMethod.COD && !_customerOrder.isPaid()) {
                _customerOrder.setPaymentStatus(PaymentStatus.PAID);
                _customerOrder.setPaidAt(LocalDateTime.now());
                collected = true;
            }
            boolean refundNeeded = newStatus == OrderStatus.CANCELLED && _customerOrder.isPaid();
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
        return Transactions.run(() -> {
            CustomerOrder _customerOrder = orderRepository.findByRazorpayOrderIdForUpdate(razorpayOrderId).orElse(null);
            if (_customerOrder == null || (userId != null && !_customerOrder.getUser().getId().equals(userId))) {
                return new PaymentResult(PaymentOutcome.NOT_FOUND, null);
            }
            if (_customerOrder.isPaid()) {
                return new PaymentResult(PaymentOutcome.ALREADY_PAID, _customerOrder.getId());
            }
            if (amountPaise != null && amountPaise != _customerOrder.getAmountInPaise()) {
                return new PaymentResult(PaymentOutcome.AMOUNT_MISMATCH, _customerOrder.getId());
            }
            // Money was received online even if the customer had meanwhile switched to COD.
            _customerOrder.setPaymentMethod(PaymentMethod.ONLINE);
            _customerOrder.setPaymentStatus(PaymentStatus.PAID);
            _customerOrder.setRazorpayPaymentId(paymentId);
            _customerOrder.setPaidAt(LocalDateTime.now());
            if (_customerOrder.getStatus() == OrderStatus.CANCELLED) {
                return new PaymentResult(PaymentOutcome.RECORDED_NEEDS_REFUND, _customerOrder.getId());
            }
            if (_customerOrder.getStatus() == OrderStatus.PENDING) {
                _customerOrder.setStatus(OrderStatus.PAID);
            }
            return new PaymentResult(PaymentOutcome.RECORDED, _customerOrder.getId());
        });
    }

    /** Stores the Razorpay order id unless one was already set (e.g. by another tab); returns the one in force. */
    public String attachRazorpayOrder(long orderId, String razorpayOrderId) {
        return Transactions.run(() -> {
            orderRepository.setRazorpayOrderIdIfAbsent(orderId, razorpayOrderId);
            return orderRepository.findRazorpayOrderId(orderId);
        });
    }

    /** Lets the customer pay an unpaid online order by Cash on Delivery instead. Returns true if switched. */
    public boolean switchToCashOnDelivery(long orderId, long userId) {
        return orderRepository.switchToCashOnDelivery(orderId, userId);
    }
}
