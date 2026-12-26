package com.ecommerce.repositories.interfaces;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.ecommerce.models.order.CustomerOrder;
import com.ecommerce.models.order.DeliveryAddress;

/** Stored orders. */
public interface OrderRepository {

    /** One order with its lines, only if it belongs to the user. */
    Optional<CustomerOrder> findForUser(long orderId, long userId);

    /** One order with customer, lines and products. */
    Optional<CustomerOrder> findWithDetails(long orderId);

    List<CustomerOrder> findByUser(long userId);

    List<CustomerOrder> findForReport(LocalDateTime from, LocalDateTime to);

    Optional<DeliveryAddress> findLastAddress(long userId);

    /** Null if none is set. */
    String findRazorpayOrderId(long orderId);

    /** Locks the order until the transaction ends; changes made to it are saved at commit. */
    Optional<CustomerOrder> findByIdForUpdate(long orderId);

    /** Locks the order until the transaction ends; changes made to it are saved at commit. */
    Optional<CustomerOrder> findByRazorpayOrderIdForUpdate(String razorpayOrderId);

    void save(CustomerOrder order);

    void setRazorpayOrderIdIfAbsent(long orderId, String razorpayOrderId);

    /** Only a pending, unpaid online order of this user is changed. Returns true if it was. */
    boolean switchToCashOnDelivery(long orderId, long userId);
}
