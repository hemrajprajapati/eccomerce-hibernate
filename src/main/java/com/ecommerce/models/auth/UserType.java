package com.ecommerce.models.auth;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static com.ecommerce.models.auth.Permission.*;

/**
 * Value of users.user_type. Admin and the staff types work in the back office; End Users are customers.
 * The permissions given here are only the DEFAULTS: the live permissions of the staff types are stored in
 * the user_type_permissions table and edited by an Admin on /admin/permissions (see PermissionMatrix).
 */
public enum UserType {
    ADMIN("Admin", false, EnumSet.allOf(Permission.class)),
    SALES_MANAGER("Sales Manager", true,
            EnumSet.of(VIEW_DASHBOARD, VIEW_ORDER_REPORT, UPDATE_ORDER_STATUS, VIEW_USER_REPORT, MANAGE_TEAM)),
    TECHNICAL_ARCHITECT("Technical Architect", true,
            EnumSet.of(VIEW_DASHBOARD, VIEW_ORDER_REPORT, VIEW_USER_REPORT)),
    EMPLOYEE("Employee", true,
            EnumSet.of(VIEW_DASHBOARD, VIEW_ORDER_REPORT)),
    END_USER("End User", false, EnumSet.noneOf(Permission.class));

    private final String label;
    private final boolean staff;
    private final Set<Permission> defaultPermissions;

    UserType(String label, boolean staff, Set<Permission> defaultPermissions) {
        this.label = label;
        this.staff = staff;
        this.defaultPermissions = defaultPermissions;
    }

    public String getLabel() { return label; }

    /** True for the staff types an admin creates (Sales Manager, Technical Architect, Employee). */
    public boolean isStaff() { return staff; }

    /** Admin or staff: may enter the back office (/admin). */
    public boolean isBackOffice() { return this == ADMIN || staff; }

    /** Built-in defaults, used to seed user_type_permissions and for "Reset to defaults". */
    public Set<Permission> getDefaultPermissions() { return defaultPermissions; }

    /** Current permissions (from the database via PermissionMatrix). */
    public Set<Permission> getPermissions() { return PermissionMatrix.of(this); }

    public boolean has(Permission _permission) { return getPermissions().contains(_permission); }

    public static List<UserType> staffTypes() {
        return Arrays.stream(values()).filter(UserType::isStaff).toList();
    }

    /**
     * Staff types this user type may create: Admin creates every staff type;
     * a Sales Manager creates only Employees (and becomes their supervisor); others none.
     */
    public List<UserType> creatableTypes() {
        if (has(MANAGE_STAFF)) return staffTypes();
        if (has(MANAGE_TEAM)) return List.of(EMPLOYEE);
        return List.of();
    }
}
