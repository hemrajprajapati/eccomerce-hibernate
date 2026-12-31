package com.ecommerce.dto.common;

import java.util.List;

import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.dto.order.OrderStatsResponseDto;

/** Everything on the admin dashboard. */
public final class DashboardResponseDto {

    private final long endUserCount;
    private final long adminCount;
    private final long staffCount;
    private final long newUsers7d;
    private final long productCount;
    private final OrderStatsResponseDto stats;
    private final List<OrderResponseDto> recentOrders;
    private final List<UserResponseDto> recentUsers;

    public DashboardResponseDto(long endUserCount, long adminCount, long staffCount, long newUsers7d,
                                long productCount, OrderStatsResponseDto stats, List<OrderResponseDto> recentOrders,
                                List<UserResponseDto> recentUsers) {
        this.endUserCount = endUserCount;
        this.adminCount = adminCount;
        this.staffCount = staffCount;
        this.newUsers7d = newUsers7d;
        this.productCount = productCount;
        this.stats = stats;
        this.recentOrders = recentOrders;
        this.recentUsers = recentUsers;
    }

    public long getEndUserCount() { return endUserCount; }
    public long getAdminCount() { return adminCount; }
    public long getStaffCount() { return staffCount; }
    /** Users who registered in the last 7 days. */
    public long getNewUsers7d() { return newUsers7d; }
    public long getProductCount() { return productCount; }
    public OrderStatsResponseDto getStats() { return stats; }
    public List<OrderResponseDto> getRecentOrders() { return recentOrders; }
    public List<UserResponseDto> getRecentUsers() { return recentUsers; }
}
