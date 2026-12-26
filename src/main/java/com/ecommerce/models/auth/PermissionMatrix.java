package com.ecommerce.models.auth;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * In-memory copy of the user_type_permissions table, used by {@link UserType#has(Permission)}.
 * Loaded at startup and replaced whenever an admin saves the Permissions page (PermissionService).
 * Until it is loaded, each type's built-in defaults apply.
 */
public final class PermissionMatrix {

    private static volatile Map<UserType, Set<Permission>> current = null;

    private PermissionMatrix() {
    }

    public static Set<Permission> of(UserType type) {
        if (type == UserType.ADMIN) return EnumSet.allOf(Permission.class);  // Admin always has everything
        if (!type.isStaff()) return EnumSet.noneOf(Permission.class);        // End users: none
        Map<UserType, Set<Permission>> _permissionsByType = current;
        Set<Permission> _permissions = _permissionsByType == null ? type.getDefaultPermissions() : _permissionsByType.get(type);
        return _permissions == null ? EnumSet.noneOf(Permission.class) : _permissions;
    }

    /** Replaces the whole matrix (staff types only; MANAGE_STAFF is always removed for them). */
    public static void replace(Map<UserType, Set<Permission>> matrix) {
        Map<UserType, Set<Permission>> copy = new EnumMap<>(UserType.class);
        for (UserType _userType : UserType.staffTypes()) {
            EnumSet<Permission> _permissions = EnumSet.noneOf(Permission.class);
            Set<Permission> given = matrix.get(_userType);
            if (given != null) _permissions.addAll(given);
            _permissions.remove(Permission.MANAGE_STAFF);
            copy.put(_userType, Collections.unmodifiableSet(_permissions));
        }
        current = Collections.unmodifiableMap(copy);
    }
}
