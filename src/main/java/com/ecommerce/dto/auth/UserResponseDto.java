package com.ecommerce.dto.auth;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

import org.hibernate.Hibernate;

import com.ecommerce.models.auth.Permission;
import com.ecommerce.models.auth.User;
import com.ecommerce.models.auth.UserType;

/**
 * A user as shown to clients, and as kept in the session ("user") after login.
 * Never holds the password hash, the linked Facebook / Google IDs or the verified phone.
 */
public final class UserResponseDto {

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd MMM yyyy");

    private final Long id;
    private final String fullName;
    private final String email;
    private final UserType userType;
    private final boolean active;
    private final Long supervisorId;
    private final String supervisorName;
    private final LocalDateTime createdAt;

    private UserResponseDto(User _user) {
        this.id = _user.getId();
        this.fullName = _user.getFullName();
        this.email = _user.getEmail();
        this.userType = _user.getUserType();
        this.active = _user.isActive();
        this.createdAt = _user.getCreatedAt();
        User _supervisor = _user.getSupervisor();
        if (_supervisor == null) {
            this.supervisorId = null;
        } else {
            this.supervisorId = _supervisor.getId(); // known without loading the supervisor
        }
        if (_supervisor != null && Hibernate.isInitialized(_supervisor)) {
            this.supervisorName = _supervisor.getFullName();
        } else {
            this.supervisorName = null; // none, or not fetched by this query
        }
    }

    public static UserResponseDto fromEntity(User _user) {
        return new UserResponseDto(_user);
    }

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public UserType getUserType() { return userType; }
    public boolean isActive() { return active; }
    public Long getSupervisorId() { return supervisorId; }
    /** Null if there is no supervisor, or the query did not load them. */
    public String getSupervisorName() { return supervisorName; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public String getCreatedAtFormatted() {
        if (createdAt == null) {
            return "";
        } else {
            return createdAt.format(DISPLAY);
        }
    }

    public boolean isAdmin() { return userType == UserType.ADMIN; }
    public boolean isBackOffice() { return userType != null && userType.isBackOffice(); }

    /** True if this (active) user's type grants the permission now. */
    public boolean can(Permission _permission) {
        return active && userType != null && userType.has(_permission);
    }

    /** For JSP: ${user.access['VIEW_ORDER_REPORT']} */
    public Map<String, Boolean> getAccess() {
        Map<String, Boolean> _accessByPermission = new HashMap<>();
        for (Permission _permission : Permission.values()) {
            _accessByPermission.put(_permission.name(), can(_permission));
        }
        return _accessByPermission;
    }
}
