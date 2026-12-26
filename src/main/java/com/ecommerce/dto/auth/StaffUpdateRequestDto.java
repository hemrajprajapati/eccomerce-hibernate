package com.ecommerce.dto.auth;

import com.ecommerce.models.auth.UserType;

/**
 * Change to an existing staff account, on the back-office staff page only. Each action reads userId and its own
 * field: type → userType, supervisor → supervisorId (null clears it), active → active.
 */
public record StaffUpdateRequestDto(Long userId, UserType userType, Long supervisorId, Boolean active) {
}
