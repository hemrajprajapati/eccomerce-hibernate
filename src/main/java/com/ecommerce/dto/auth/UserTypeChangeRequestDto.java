package com.ecommerce.dto.auth;

import com.ecommerce.models.auth.UserType;

/** Admin only: changes a user's type from the user report. returnQuery restores the report's filters afterwards. */
public record UserTypeChangeRequestDto(Long userId, UserType newUserType, String returnQuery) {
}
