package com.ecommerce.dto.order;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import com.ecommerce.services.OrderView;
import com.ecommerce.models.order.OrderStatus;
import com.ecommerce.models.payment.PaymentMethod;
import com.ecommerce.models.payment.PaymentStatus;

/** Totals over a list of orders, for report and dashboard cards. Cancelled orders never count as revenue. */
public class OrderStatsResponseDto {

    private final int count;
    private final BigDecimal revenue;
    private final BigDecimal avgOrder;
    private final int itemsSold;
    private final long paidCount;
    private final BigDecimal paidTotal;
    private final BigDecimal onlinePaidTotal;
    private final BigDecimal codPaidTotal;
    private final long codPendingCount;
    private final BigDecimal codPendingTotal;
    private final long onlinePendingCount;
    private final Map<OrderStatus, Long> statusCounts = new EnumMap<>(OrderStatus.class);
    private final Map<OrderView, Long> viewCounts = new EnumMap<>(OrderView.class);

    public OrderStatsResponseDto(List<OrderResponseDto> orders) {
        Predicate<OrderResponseDto> live = _orderResponseDto -> _orderResponseDto.getStatus() != OrderStatus.CANCELLED;
        Predicate<OrderResponseDto> paid = _orderResponseDto -> _orderResponseDto.getPaymentStatus() == PaymentStatus.PAID;
        Predicate<OrderResponseDto> cod = _orderResponseDto -> _orderResponseDto.getPaymentMethod() == PaymentMethod.COD;
        Predicate<OrderResponseDto> pendingLive = _orderResponseDto -> live.test(_orderResponseDto) && !paid.test(_orderResponseDto);

        count = orders.size();
        revenue = sum(orders, live);
        long billable = orders.stream().filter(live).count();
        if (billable == 0) {
            avgOrder = BigDecimal.ZERO;
        } else {
            avgOrder = revenue.divide(BigDecimal.valueOf(billable), 2, RoundingMode.HALF_UP);
        }
        itemsSold = orders.stream().filter(live).mapToInt(OrderResponseDto::getItemCount).sum();
        paidCount = orders.stream().filter(paid).count();
        paidTotal = sum(orders, paid);
        onlinePaidTotal = sum(orders, paid.and(cod.negate()));
        codPaidTotal = sum(orders, paid.and(cod));
        codPendingCount = orders.stream().filter(pendingLive.and(cod)).count();
        codPendingTotal = sum(orders, pendingLive.and(cod));
        onlinePendingCount = orders.stream().filter(pendingLive.and(cod.negate())).count();
        for (OrderStatus _orderStatus : OrderStatus.values()) {
            statusCounts.put(_orderStatus, 0L);
        }
        orders.forEach(_orderResponseDto -> statusCounts.merge(_orderResponseDto.getStatus(), 1L, Long::sum));
        for (OrderView _orderView : OrderView.values()) {
            viewCounts.put(_orderView, orders.stream().filter(_orderView::matches).count());
        }
    }

    private static BigDecimal sum(List<OrderResponseDto> orders, Predicate<OrderResponseDto> which) {
        return orders.stream().filter(which).map(OrderResponseDto::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public int getCount() { return count; }
    public BigDecimal getRevenue() { return revenue; }
    public BigDecimal getAvgOrder() { return avgOrder; }
    public int getItemsSold() { return itemsSold; }
    public long getPaidCount() { return paidCount; }
    public BigDecimal getPaidTotal() { return paidTotal; }
    public BigDecimal getOnlinePaidTotal() { return onlinePaidTotal; }
    public BigDecimal getCodPaidTotal() { return codPaidTotal; }
    public long getCodPendingCount() { return codPendingCount; }
    public BigDecimal getCodPendingTotal() { return codPendingTotal; }
    public long getOnlinePendingCount() { return onlinePendingCount; }
    /** Keyed by status name ("PENDING", ...) so JSPs can use statusCounts['PENDING']. */
    public Map<String, Long> getStatusCounts() {
        Map<String, Long> _countsByStatus = new java.util.LinkedHashMap<>();
        statusCounts.forEach((_orderStatus, _count) -> _countsByStatus.put(_orderStatus.name(), _count));
        return _countsByStatus;
    }
    /** Keyed by view key ("all", "paid", ...) for easy JSP lookup. */
    public Map<String, Long> getViewCounts() {
        Map<String, Long> _countsByView = new java.util.LinkedHashMap<>();
        viewCounts.forEach((_orderView, _count) -> _countsByView.put(_orderView.getKey(), _count));
        return _countsByView;
    }
}
