package com.ecommerce.dto.auth;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import com.ecommerce.models.auth.Permission;
import com.ecommerce.models.auth.UserType;

/** A staff type and the permissions it has now. */
public final class UserTypePermissionsResponseDto {

    private final UserType userType;
    private final Set<Permission> permissions;

    private UserTypePermissionsResponseDto(UserType userType) {
        this.userType = userType;
        this.permissions = Collections.unmodifiableSet(new TreeSet<>(userType.getPermissions()));
    }

    public static List<UserTypePermissionsResponseDto> ofStaffTypes() {
        return UserType.staffTypes().stream().map(UserTypePermissionsResponseDto::new).toList();
    }

    public UserType getUserType() { return userType; }
    public String getLabel() { return userType.getLabel(); }
    public Set<Permission> getPermissions() { return permissions; }
}
