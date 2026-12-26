package com.ecommerce.dao.interfaces;

import java.time.LocalDateTime;
import java.util.List;

import com.ecommerce.models.order.CustomerOrder;
import com.ecommerce.models.order.DeliveryAddress;

/** Queries on the orders and order_items tables. Methods returning one row return null if there is none. */
public interface OrderDao {

    /** One order with its lines, only if it belongs to the user. */
    CustomerOrder findByIdAndUserId(long orderId, long userId);

    /** One order with customer, lines and products. */
    CustomerOrder findWithDetails(long orderId);

    /** The user's orders, newest first, with lines. */
    List<CustomerOrder> findByUserId(long userId);

    /** Orders between from (inclusive) and to (exclusive), newest first; nulls mean "no filter". */
    List<CustomerOrder> findByOrderDate(LocalDateTime from, LocalDateTime to);

    /** The delivery address of the user's most recent order. */
    DeliveryAddress findLastAddress(long userId);

    String findRazorpayOrderId(long orderId);

    /** Locks the row until the transaction ends. */
    CustomerOrder findByIdForUpdate(long orderId);

    /** Locks the row until the transaction ends. */
    CustomerOrder findByRazorpayOrderIdForUpdate(String razorpayOrderId);

    void save(CustomerOrder order);

    /** Leaves an id that is already set unchanged. */
    void updateRazorpayOrderIdIfNull(long orderId, String razorpayOrderId);

    /** Changes a pending, unpaid online order of this user to COD. Returns the number of orders changed. */
    int updateOnlineToCod(long orderId, long userId);
}
