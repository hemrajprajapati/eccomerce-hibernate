package com.ecommerce.dto.auth;

import com.ecommerce.dto.common.Texts;

/** Step 1 of a password reset: the email to verify. step=reset means step 2, see {@link PasswordResetRequestDto}. */
public record ForgotPasswordRequestDto(String step, String email) {

    public ForgotPasswordRequestDto {
        email = Texts.email(email);
    }

    public boolean isReset() {
        return "reset".equals(step);
    }
}
