package com.ecommerce.models.auth;

import com.ecommerce.models.common.BaseEntity;

import jakarta.persistence.*;

/** One row of user_type_permissions: this user_type has this permission. */
@Entity
@Table(name = "user_type_permissions",
        uniqueConstraints = @UniqueConstraint(name = "uk_user_type_permission", columnNames = {"user_type", "permission"}))
public class UserTypePermission extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "user_type", nullable = false, length = 20)
    private UserType userType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private Permission permission;

    public UserTypePermission() {
    }

    public UserTypePermission(UserType userType, Permission permission) {
        this.userType = userType;
        this.permission = permission;
    }

    public UserType getUserType() { return userType; }
    public Permission getPermission() { return permission; }
}
