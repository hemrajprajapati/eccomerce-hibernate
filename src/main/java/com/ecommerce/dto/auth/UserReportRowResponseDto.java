package com.ecommerce.dto.auth;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

import com.ecommerce.models.auth.UserType;

/** One row of the user report: a user plus their order totals. */
public final class UserReportRowResponseDto {

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd MMM yyyy");

    private final Long id;
    private final String fullName;
    private final String email;
    private final UserType userType;
    private final LocalDateTime createdAt;
    private final String createdAtFormatted;
    private final long orderCount;
    private final BigDecimal totalSpent;

    /** Called by the report query in UserDao; the totals are null for a user without orders. */
    public UserReportRowResponseDto(Long id, String fullName, String email, UserType userType, LocalDateTime createdAt,
                                    Long orderCount, BigDecimal totalSpent) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.userType = userType;
        this.createdAt = createdAt;
        if (createdAt == null) {
            this.createdAtFormatted = "";
        } else {
            this.createdAtFormatted = createdAt.format(DISPLAY);
        }
        this.orderCount = Objects.requireNonNullElse(orderCount, 0L);
        this.totalSpent = Objects.requireNonNullElse(totalSpent, BigDecimal.ZERO);
    }

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public UserType getUserType() { return userType; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public String getCreatedAtFormatted() { return createdAtFormatted; }
    public long getOrderCount() { return orderCount; }
    public BigDecimal getTotalSpent() { return totalSpent; }
}
