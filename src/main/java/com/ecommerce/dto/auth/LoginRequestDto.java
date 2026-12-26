package com.ecommerce.dto.auth;

import com.ecommerce.dto.common.Texts;

public record LoginRequestDto(String email, String password) {

    public LoginRequestDto {
        email = Texts.email(email);
        password = Texts.orEmpty(password);
    }

    /** Without the password, so it can't end up in a log. */
    @Override
    public String toString() {
        return "LoginRequestDto[email=" + email + "]";
    }
}
