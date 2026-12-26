package com.ecommerce.dto.auth;

import java.util.List;

/**
 * Admin only: the permissions of every staff type, as "SALES_MANAGER:VIEW_DASHBOARD" entries. What is not
 * listed is taken away. action=reset ignores the list and restores the defaults.
 */
public record PermissionsRequestDto(String action, List<String> grant) {

    public boolean isReset() {
        return "reset".equals(action);
    }
}
