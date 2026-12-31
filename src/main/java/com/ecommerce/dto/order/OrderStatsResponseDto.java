package com.ecommerce.dto.order;

import java.math.BigDecimal;
import java.util.Map;

/** Totals over a list of orders, for report and dashboard cards, calculated by OrderService. */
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
    private final Map<String, Long> statusCounts;
    private final Map<String, Long> viewCounts;

    /**
     * @param statusCounts orders per status name ("PENDING", ...)
     * @param viewCounts   orders per report view key ("all", "paid", ...)
     */
    public OrderStatsResponseDto(int count, BigDecimal revenue, BigDecimal avgOrder, int itemsSold, long paidCount,
                                 BigDecimal paidTotal, BigDecimal onlinePaidTotal, BigDecimal codPaidTotal,
                                 long codPendingCount, BigDecimal codPendingTotal, long onlinePendingCount,
                                 Map<String, Long> statusCounts, Map<String, Long> viewCounts) {
        this.count = count;
        this.revenue = revenue;
        this.avgOrder = avgOrder;
        this.itemsSold = itemsSold;
        this.paidCount = paidCount;
        this.paidTotal = paidTotal;
        this.onlinePaidTotal = onlinePaidTotal;
        this.codPaidTotal = codPaidTotal;
        this.codPendingCount = codPendingCount;
        this.codPendingTotal = codPendingTotal;
        this.onlinePendingCount = onlinePendingCount;
        this.statusCounts = statusCounts;
        this.viewCounts = viewCounts;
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
    public Map<String, Long> getStatusCounts() { return statusCounts; }
    /** Keyed by view key ("all", "paid", ...) for easy JSP lookup. */
    public Map<String, Long> getViewCounts() { return viewCounts; }
}
