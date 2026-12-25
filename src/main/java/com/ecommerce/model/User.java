package com.ecommerce.model;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    /** BCrypt hash; null for accounts that only sign in with Facebook. */
    @Column(name = "password_hash", length = 72)
    private String passwordHash;

    /** How the account was created: LOCAL (email + password) or FACEBOOK. */
    @Enumerated(EnumType.STRING)
    @Column(name = "auth_provider", nullable = false, length = 20)
    @ColumnDefault("'LOCAL'")
    private AuthProvider authProvider = AuthProvider.LOCAL;

    /** Facebook user ID, once the account is created with or linked to Facebook. */
    @Column(name = "facebook_id", unique = true, length = 64)
    private String facebookId;

    /** Google account ID ("sub"), once the account is created with or linked to Google. */
    @Column(name = "google_id", unique = true, length = 64)
    private String googleId;

    /** ADMIN, a staff type (SALES_MANAGER, TECHNICAL_ARCHITECT, EMPLOYEE) or END_USER (customer). */
    @Enumerated(EnumType.STRING)
    @Column(name = "user_type", nullable = false, length = 20)
    @ColumnDefault("'END_USER'")
    private UserType userType = UserType.END_USER;

    /** For Employees: the Sales Manager (or other staff) who supervises them. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supervisor_id")
    private User supervisor;

    /** Deactivated accounts cannot sign in (like freezing a user in Salesforce). */
    @Column(nullable = false)
    @ColumnDefault("true")
    private boolean active = true;

    /** Mobile number (10 digits) confirmed by OTP at checkout; null until verified. */
    @Column(name = "verified_phone", length = 10)
    private String verifiedPhone;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public User() {
    }

    public User(String fullName, String email, String passwordHash) {
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public UserType getUserType() { return userType; }
    public void setUserType(UserType userType) { this.userType = userType; }
    public boolean hasPassword() { return passwordHash != null && !passwordHash.isEmpty(); }
    public AuthProvider getAuthProvider() { return authProvider; }
    public void setAuthProvider(AuthProvider authProvider) { this.authProvider = authProvider; }
    public String getFacebookId() { return facebookId; }
    public void setFacebookId(String facebookId) { this.facebookId = facebookId; }
    public String getGoogleId() { return googleId; }
    public void setGoogleId(String googleId) { this.googleId = googleId; }

    /** The linked ID for a social provider (null for LOCAL or when not linked). */
    public String getSocialId(AuthProvider provider) {
        return switch (provider) {
            case FACEBOOK -> facebookId;
            case GOOGLE -> googleId;
            case LOCAL -> null;
        };
    }

    public void setSocialId(AuthProvider provider, String id) {
        switch (provider) {
            case FACEBOOK -> facebookId = id;
            case GOOGLE -> googleId = id;
            case LOCAL -> throw new IllegalArgumentException("LOCAL has no social ID");
        }
    }
    public User getSupervisor() { return supervisor; }
    public void setSupervisor(User supervisor) { this.supervisor = supervisor; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public String getVerifiedPhone() { return verifiedPhone; }
    public void setVerifiedPhone(String verifiedPhone) { this.verifiedPhone = verifiedPhone; }
    public boolean isStaff() { return userType != null && userType.isStaff(); }
    public boolean isBackOffice() { return userType != null && userType.isBackOffice(); }

    /** True if this (active) user's type grants the permission. */
    public boolean can(Permission permission) {
        return active && userType != null && userType.has(permission);
    }

    /** For JSP: ${user.access['VIEW_ORDER_REPORT']} */
    public java.util.Map<String, Boolean> getAccess() {
        java.util.Map<String, Boolean> m = new java.util.HashMap<>();
        for (Permission p : Permission.values()) m.put(p.name(), can(p));
        return m;
    }

    public String getCreatedAtFormatted() {
        return createdAt == null ? "" : createdAt.format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy"));
    }

    public boolean isAdmin() { return userType == UserType.ADMIN; }
}
