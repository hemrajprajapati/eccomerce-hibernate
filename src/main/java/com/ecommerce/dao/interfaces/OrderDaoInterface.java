package com.ecommerce.dao.interfaces;

import java.time.LocalDateTime;
import java.util.List;

import com.ecommerce.dto.order.DeliveryAddressResponseDto;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.models.order.CustomerOrder;

/**
 * Queries on the orders and order_items tables. Methods returning one row return null if there is none.
 * Reads return DTOs; only the ...ForUpdate methods return the entity, because the caller changes it.
 */
public interface OrderDaoInterface {

    /** One order with its lines, only if it belongs to the user. */
    OrderResponseDto findByIdAndUserId(long orderId, long userId);

    /** One order with customer, lines and products. */
    OrderResponseDto findWithDetails(long orderId);

    /** The user's orders, newest first, with lines. */
    List<OrderResponseDto> findByUserId(long userId);

    /** Orders between from (inclusive) and to (exclusive), newest first; nulls mean "no filter". */
    List<OrderResponseDto> findByOrderDate(LocalDateTime from, LocalDateTime to);

    /** The delivery address of the user's most recent order. */
    DeliveryAddressResponseDto findLastAddress(long userId);

    String findRazorpayOrderId(long orderId);

    /** Locks the row until the transaction ends. */
    CustomerOrder findByIdForUpdate(long orderId);

    /** Locks the row until the transaction ends. */
    CustomerOrder findByRazorpayOrderIdForUpdate(String razorpayOrderId);

    /** Stores a new order and returns it as a DTO. */
    OrderResponseDto save(CustomerOrder order);

    /** Leaves an id that is already set unchanged. */
    void updateRazorpayOrderIdIfNull(long orderId, String razorpayOrderId);

    /** Changes a pending, unpaid online order of this user to COD. Returns the number of orders changed. */
    int updateOnlineToCod(long orderId, long userId);
}
