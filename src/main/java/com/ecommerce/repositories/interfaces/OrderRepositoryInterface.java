package com.ecommerce.repositories.interfaces;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.ecommerce.dto.order.DeliveryAddressResponseDto;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.models.order.CustomerOrder;

/** Stored orders. */
public interface OrderRepositoryInterface {

    /** One order with its lines, only if it belongs to the user. */
    Optional<OrderResponseDto> findForUser(long orderId, long userId);

    /** One order with customer, lines and products. */
    Optional<OrderResponseDto> findWithDetails(long orderId);

    List<OrderResponseDto> findByUser(long userId);

    List<OrderResponseDto> findForReport(LocalDateTime from, LocalDateTime to);

    Optional<DeliveryAddressResponseDto> findLastAddress(long userId);

    /** Null if none is set. */
    String findRazorpayOrderId(long orderId);

    /** Locks the order until the transaction ends; changes made to it are saved at commit. */
    Optional<CustomerOrder> findByIdForUpdate(long orderId);

    /** Locks the order until the transaction ends; changes made to it are saved at commit. */
    Optional<CustomerOrder> findByRazorpayOrderIdForUpdate(String razorpayOrderId);

    /** Stores a new order and returns it as a DTO. */
    OrderResponseDto save(CustomerOrder order);

    void setRazorpayOrderIdIfAbsent(long orderId, String razorpayOrderId);

    /** Only a pending, unpaid online order of this user is changed. Returns true if it was. */
    boolean switchToCashOnDelivery(long orderId, long userId);
}
