package com.ecommerce.repositories;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.ecommerce.dao.OrderDao;
import com.ecommerce.dao.interfaces.OrderDaoInterface;
import com.ecommerce.dto.order.DeliveryAddressResponseDto;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.models.order.CustomerOrder;
import com.ecommerce.repositories.interfaces.OrderRepositoryInterface;

/** {@link OrderRepositoryInterface} backed by {@link OrderDaoInterface}, which has the queries. */
public class OrderRepository implements OrderRepositoryInterface {

    private final OrderDaoInterface orderDao = new OrderDao();

    @Override
    public Optional<OrderResponseDto> findForUser(long orderId, long userId) {
        return Optional.ofNullable(orderDao.findByIdAndUserId(orderId, userId));
    }

    @Override
    public Optional<OrderResponseDto> findWithDetails(long orderId) {
        return Optional.ofNullable(orderDao.findWithDetails(orderId));
    }

    @Override
    public List<OrderResponseDto> findByUser(long userId) {
        return orderDao.findByUserId(userId);
    }

    @Override
    public List<OrderResponseDto> findForReport(LocalDateTime from, LocalDateTime to) {
        return orderDao.findByOrderDate(from, to);
    }

    @Override
    public Optional<DeliveryAddressResponseDto> findLastAddress(long userId) {
        return Optional.ofNullable(orderDao.findLastAddress(userId));
    }

    @Override
    public String findRazorpayOrderId(long orderId) {
        return orderDao.findRazorpayOrderId(orderId);
    }

    @Override
    public Optional<CustomerOrder> findByIdForUpdate(long orderId) {
        return Optional.ofNullable(orderDao.findByIdForUpdate(orderId));
    }

    @Override
    public Optional<CustomerOrder> findByRazorpayOrderIdForUpdate(String razorpayOrderId) {
        return Optional.ofNullable(orderDao.findByRazorpayOrderIdForUpdate(razorpayOrderId));
    }

    @Override
    public OrderResponseDto save(CustomerOrder order) {
        return orderDao.save(order);
    }

    @Override
    public void setRazorpayOrderIdIfAbsent(long orderId, String razorpayOrderId) {
        orderDao.updateRazorpayOrderIdIfNull(orderId, razorpayOrderId);
    }

    @Override
    public boolean switchToCashOnDelivery(long orderId, long userId) {
        return orderDao.updateOnlineToCod(orderId, userId) > 0;
    }
}
