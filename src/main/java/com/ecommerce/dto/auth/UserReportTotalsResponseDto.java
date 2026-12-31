package com.ecommerce.dto.auth;

import java.math.BigDecimal;

/** Totals over the rows of the user report, calculated by UserService. */
public final class UserReportTotalsResponseDto {

    private final long adminCount;
    private final long staffCount;
    private final long endUserCount;
    private final long buyerCount;
    private final BigDecimal totalSpent;

    public UserReportTotalsResponseDto(long adminCount, long staffCount, long endUserCount, long buyerCount,
                                       BigDecimal totalSpent) {
        this.adminCount = adminCount;
        this.staffCount = staffCount;
        this.endUserCount = endUserCount;
        this.buyerCount = buyerCount;
        this.totalSpent = totalSpent;
    }

    public long getAdminCount() { return adminCount; }
    public long getStaffCount() { return staffCount; }
    public long getEndUserCount() { return endUserCount; }
    /** Users with at least one order. */
    public long getBuyerCount() { return buyerCount; }
    public BigDecimal getTotalSpent() { return totalSpent; }
}
