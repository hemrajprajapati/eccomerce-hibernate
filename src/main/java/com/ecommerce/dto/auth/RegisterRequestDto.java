package com.ecommerce.dto.auth;

import com.ecommerce.dto.common.Texts;

/** Sign-up form. The account type is not a field: everyone who registers is an End User. */
public record RegisterRequestDto(String fullName, String email, String password, String confirmPassword) {

    public RegisterRequestDto {
        fullName = Texts.trim(fullName);
        email = Texts.email(email);
        password = Texts.orEmpty(password);
        confirmPassword = Texts.orEmpty(confirmPassword);
    }

    /** Without the passwords, so they can't end up in a log. */
    @Override
    public String toString() {
        return "RegisterRequestDto[email=" + email + "]";
    }
}
