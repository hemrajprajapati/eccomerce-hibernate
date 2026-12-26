package com.ecommerce.dto.auth;

import com.ecommerce.dto.common.Texts;

/** Step 2 of a password reset. The email is not a field: it is the one verified in step 1, kept in the session. */
public record PasswordResetRequestDto(String password, String confirmPassword) {

    public PasswordResetRequestDto {
        password = Texts.orEmpty(password);
        confirmPassword = Texts.orEmpty(confirmPassword);
    }

    /** Without the passwords, so they can't end up in a log. */
    @Override
    public String toString() {
        return "PasswordResetRequestDto[]";
    }
}
