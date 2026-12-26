package com.ecommerce.repositories;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.ecommerce.dao.OrderDaoImpl;
import com.ecommerce.dao.interfaces.OrderDao;
import com.ecommerce.models.order.CustomerOrder;
import com.ecommerce.models.order.DeliveryAddress;
import com.ecommerce.repositories.interfaces.OrderRepository;

/** {@link OrderRepository} backed by {@link OrderDao}, which has the queries. */
public class OrderRepositoryImpl implements OrderRepository {

    private final OrderDao orderDao = new OrderDaoImpl();

    @Override
    public Optional<CustomerOrder> findForUser(long orderId, long userId) {
        return Optional.ofNullable(orderDao.findByIdAndUserId(orderId, userId));
    }

    @Override
    public Optional<CustomerOrder> findWithDetails(long orderId) {
        return Optional.ofNullable(orderDao.findWithDetails(orderId));
    }

    @Override
    public List<CustomerOrder> findByUser(long userId) {
        return orderDao.findByUserId(userId);
    }

    @Override
    public List<CustomerOrder> findForReport(LocalDateTime from, LocalDateTime to) {
        return orderDao.findByOrderDate(from, to);
    }

    @Override
    public Optional<DeliveryAddress> findLastAddress(long userId) {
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
    public void save(CustomerOrder order) {
        orderDao.save(order);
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
