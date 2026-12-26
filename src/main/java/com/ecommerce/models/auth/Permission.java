package com.ecommerce.models.auth;

/** What a back-office user may do. Which user type gets which permission is defined in {@link UserType}. */
public enum Permission {
    VIEW_DASHBOARD("View dashboard"),
    VIEW_ORDER_REPORT("View order report"),
    UPDATE_ORDER_STATUS("Update order status"),
    VIEW_USER_REPORT("View user report"),
    /** Create Employees (they become this user's team) and activate / deactivate them. */
    MANAGE_TEAM("Create & manage own employees"),
    /** Create any staff type, change any user type, assign supervisors. Admin only. */
    MANAGE_STAFF("Manage all staff & user types");

    private final String label;

    Permission(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
