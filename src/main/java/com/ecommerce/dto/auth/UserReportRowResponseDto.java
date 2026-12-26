package com.ecommerce.dto.auth;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.models.auth.UserReportRow;
import com.ecommerce.models.auth.UserType;

/** One row of the user report: a user plus their order totals. */
public final class UserReportRowResponseDto {

    private final Long id;
    private final String fullName;
    private final String email;
    private final UserType userType;
    private final LocalDateTime createdAt;
    private final String createdAtFormatted;
    private final long orderCount;
    private final BigDecimal totalSpent;

    private UserReportRowResponseDto(UserReportRow _userReportRow) {
        this.id = _userReportRow.getId();
        this.fullName = _userReportRow.getFullName();
        this.email = _userReportRow.getEmail();
        this.userType = _userReportRow.getUserType();
        this.createdAt = _userReportRow.getCreatedAt();
        this.createdAtFormatted = _userReportRow.getCreatedAtFormatted();
        this.orderCount = _userReportRow.getOrderCount();
        this.totalSpent = _userReportRow.getTotalSpent();
    }

    public static UserReportRowResponseDto fromEntity(UserReportRow _userReportRow) {
        return new UserReportRowResponseDto(_userReportRow);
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
