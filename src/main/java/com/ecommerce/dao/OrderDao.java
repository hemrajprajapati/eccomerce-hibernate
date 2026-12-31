package com.ecommerce.dao;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceException;
import org.hibernate.query.Query;

import com.ecommerce.dao.interfaces.OrderDaoInterface;
import com.ecommerce.dto.order.DeliveryAddressResponseDto;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.models.order.CustomerOrder;
import com.ecommerce.models.order.DeliveryAddress;
import com.ecommerce.models.order.OrderStatus;
import com.ecommerce.models.payment.PaymentMethod;
import com.ecommerce.models.payment.PaymentStatus;
import com.ecommerce.util.DataAccessException;
import com.ecommerce.util.Transactions;

/** {@link OrderDaoInterface} using Hibernate. */
public class OrderDao implements OrderDaoInterface {

    @Override
    public OrderResponseDto findByIdAndUserId(long orderId, long userId) {
        try {
            return Transactions.read(_session -> toResponseDto(_session.createQuery("""
                            SELECT DISTINCT o FROM CustomerOrder o
                            JOIN FETCH o.user
                            LEFT JOIN FETCH o.items i
                            LEFT JOIN FETCH i.product
                            WHERE o.id = :id AND o.user.id = :uid""", CustomerOrder.class)
                    .setParameter("id", orderId).setParameter("uid", userId).uniqueResult()));
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load order " + orderId + " of user " + userId, _exception);
        }
    }

    @Override
    public OrderResponseDto findWithDetails(long orderId) {
        try {
            return Transactions.read(_session -> toResponseDto(_session.createQuery("""
                            SELECT DISTINCT o FROM CustomerOrder o
                            JOIN FETCH o.user
                            LEFT JOIN FETCH o.items i
                            LEFT JOIN FETCH i.product
                            WHERE o.id = :id""", CustomerOrder.class)
                    .setParameter("id", orderId).uniqueResult()));
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load order " + orderId, _exception);
        }
    }

    @Override
    public List<OrderResponseDto> findByUserId(long userId) {
        try {
            return Transactions.read(_session -> _session.createQuery("""
                            SELECT DISTINCT o FROM CustomerOrder o
                            JOIN FETCH o.user
                            LEFT JOIN FETCH o.items i
                            LEFT JOIN FETCH i.product
                            WHERE o.user.id = :uid
                            ORDER BY o.orderDate DESC""", CustomerOrder.class)
                    .setParameter("uid", userId).list().stream().map(OrderResponseDto::fromEntity).toList());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the orders of user " + userId, _exception);
        }
    }

    @Override
    public List<OrderResponseDto> findByOrderDate(LocalDateTime from, LocalDateTime to) {
        try {
            StringBuilder hql = new StringBuilder("""
                    SELECT DISTINCT o FROM CustomerOrder o
                    JOIN FETCH o.user
                    LEFT JOIN FETCH o.items i
                    LEFT JOIN FETCH i.product
                    WHERE 1 = 1""");
            if (from != null) {
                hql.append(" AND o.orderDate >= :from");
            }
            if (to != null) {
                hql.append(" AND o.orderDate < :to");
            }
            hql.append(" ORDER BY o.orderDate DESC");
            return Transactions.read(_session -> {
                Query<CustomerOrder> _query = _session.createQuery(hql.toString(), CustomerOrder.class);
                if (from != null) {
                    _query.setParameter("from", from);
                }
                if (to != null) {
                    _query.setParameter("to", to);
                }
                return _query.list().stream().map(OrderResponseDto::fromEntity).toList();
            });
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the orders from " + from + " to " + to, _exception);
        }
    }

    @Override
    public DeliveryAddressResponseDto findLastAddress(long userId) {
        try {
            return Transactions.read(_session -> DeliveryAddressResponseDto.fromEntity(_session.createQuery("""
                            SELECT o.deliveryAddress FROM CustomerOrder o
                            WHERE o.user.id = :uid AND o.deliveryAddress.fullName IS NOT NULL
                            ORDER BY o.orderDate DESC""", DeliveryAddress.class)
                    .setParameter("uid", userId).setMaxResults(1).uniqueResult()));
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the last address of user " + userId, _exception);
        }
    }

    @Override
    public String findRazorpayOrderId(long orderId) {
        try {
            return Transactions.read(_session -> _session.createQuery(
                            "SELECT o.razorpayOrderId FROM CustomerOrder o WHERE o.id = :id", String.class)
                    .setParameter("id", orderId).uniqueResult());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the Razorpay ID of order " + orderId, _exception);
        }
    }

    @Override
    public CustomerOrder findByIdForUpdate(long orderId) {
        try {
            return Transactions.required().find(CustomerOrder.class, orderId, LockModeType.PESSIMISTIC_WRITE);
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not lock order " + orderId, _exception);
        }
    }

    @Override
    public CustomerOrder findByRazorpayOrderIdForUpdate(String razorpayOrderId) {
        try {
            return Transactions.required()
                    .createQuery("SELECT o FROM CustomerOrder o WHERE o.razorpayOrderId = :r", CustomerOrder.class)
                    .setParameter("r", razorpayOrderId)
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                    .uniqueResult();
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not lock the order with Razorpay ID " + razorpayOrderId, _exception);
        }
    }

    @Override
    public OrderResponseDto save(CustomerOrder order) {
        try {
            return Transactions.write(_session -> {
                _session.persist(order);
                return OrderResponseDto.fromEntity(order); // the customer is loaded here, inside the transaction
            });
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not save the order", _exception);
        }
    }

    @Override
    public void updateRazorpayOrderIdIfNull(long orderId, String razorpayOrderId) {
        try {
            Transactions.write(_session -> _session.createMutationQuery("""
                            UPDATE CustomerOrder o SET o.razorpayOrderId = :r, o.updatedAt = local datetime
                            WHERE o.id = :id AND o.razorpayOrderId IS NULL""")
                    .setParameter("r", razorpayOrderId).setParameter("id", orderId).executeUpdate());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not set the Razorpay ID of order " + orderId, _exception);
        }
    }

    @Override
    public int updateOnlineToCod(long orderId, long userId) {
        try {
            return Transactions.write(_session -> _session.createMutationQuery("""
                            UPDATE CustomerOrder o SET o.paymentMethod = :cod, o.updatedAt = local datetime
                            WHERE o.id = :id AND o.user.id = :uid AND o.paymentMethod = :online
                              AND o.paymentStatus = :pending AND o.status = :statusPending""")
                    .setParameter("cod", PaymentMethod.COD).setParameter("online", PaymentMethod.ONLINE)
                    .setParameter("pending", PaymentStatus.PENDING).setParameter("statusPending", OrderStatus.PENDING)
                    .setParameter("id", orderId).setParameter("uid", userId)
                    .executeUpdate());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not switch order " + orderId + " to Cash on Delivery", _exception);
        }
    }

    private static OrderResponseDto toResponseDto(CustomerOrder _customerOrder) {
        if (_customerOrder == null) {
            return null;
        } else {
            return OrderResponseDto.fromEntity(_customerOrder);
        }
    }
}
