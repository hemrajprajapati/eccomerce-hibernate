package com.ecommerce.dao;

import com.ecommerce.model.UserType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** One row of the user report: a user plus their order totals. */
public class UserReportRow {

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd MMM yyyy");

    private final Long id;
    private final String fullName;
    private final String email;
    private final UserType userType;
    private final LocalDateTime createdAt;
    private final long orderCount;
    private final BigDecimal totalSpent;

    public UserReportRow(Long id, String fullName, String email, UserType userType, LocalDateTime createdAt,
                         Long orderCount, BigDecimal totalSpent) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.userType = userType;
        this.createdAt = createdAt;
        this.orderCount = orderCount == null ? 0 : orderCount;
        this.totalSpent = totalSpent == null ? BigDecimal.ZERO : totalSpent;
    }

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public UserType getUserType() { return userType; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public String getCreatedAtFormatted() { return createdAt == null ? "" : createdAt.format(DISPLAY); }
    public long getOrderCount() { return orderCount; }
    public BigDecimal getTotalSpent() { return totalSpent; }
}
