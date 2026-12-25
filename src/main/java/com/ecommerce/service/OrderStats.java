package com.ecommerce.service;

import com.ecommerce.model.CustomerOrder;
import com.ecommerce.model.OrderStatus;
import com.ecommerce.model.PaymentMethod;
import com.ecommerce.model.PaymentStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Totals over a list of orders, for report and dashboard cards. Cancelled orders never count as revenue. */
public class OrderStats {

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

    public OrderStats(List<CustomerOrder> orders) {
        Predicate<CustomerOrder> live = o -> o.getStatus() != OrderStatus.CANCELLED;
        Predicate<CustomerOrder> paid = o -> o.getPaymentStatus() == PaymentStatus.PAID;
        Predicate<CustomerOrder> cod = o -> o.getPaymentMethod() == PaymentMethod.COD;
        Predicate<CustomerOrder> pendingLive = o -> live.test(o) && !paid.test(o);

        count = orders.size();
        revenue = sum(orders, live);
        long billable = orders.stream().filter(live).count();
        avgOrder = billable == 0 ? BigDecimal.ZERO : revenue.divide(BigDecimal.valueOf(billable), 2, RoundingMode.HALF_UP);
        itemsSold = orders.stream().filter(live).mapToInt(CustomerOrder::getItemCount).sum();
        paidCount = orders.stream().filter(paid).count();
        paidTotal = sum(orders, paid);
        onlinePaidTotal = sum(orders, paid.and(cod.negate()));
        codPaidTotal = sum(orders, paid.and(cod));
        codPendingCount = orders.stream().filter(pendingLive.and(cod)).count();
        codPendingTotal = sum(orders, pendingLive.and(cod));
        onlinePendingCount = orders.stream().filter(pendingLive.and(cod.negate())).count();
        for (OrderStatus s : OrderStatus.values()) statusCounts.put(s, 0L);
        orders.forEach(o -> statusCounts.merge(o.getStatus(), 1L, Long::sum));
        for (OrderView v : OrderView.values()) viewCounts.put(v, orders.stream().filter(v::matches).count());
    }

    private static BigDecimal sum(List<CustomerOrder> orders, Predicate<CustomerOrder> which) {
        return orders.stream().filter(which).map(CustomerOrder::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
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
        Map<String, Long> m = new java.util.LinkedHashMap<>();
        statusCounts.forEach((k, v) -> m.put(k.name(), v));
        return m;
    }
    /** Keyed by view key ("all", "paid", ...) for easy JSP lookup. */
    public Map<String, Long> getViewCounts() {
        Map<String, Long> m = new java.util.LinkedHashMap<>();
        viewCounts.forEach((k, v) -> m.put(k.getKey(), v));
        return m;
    }
}
