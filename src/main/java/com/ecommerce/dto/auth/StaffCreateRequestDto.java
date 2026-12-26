package com.ecommerce.dto.auth;

import com.ecommerce.dto.common.Texts;
import com.ecommerce.models.auth.UserType;

/**
 * New staff account, on the back-office staff page only. userType is what the creator asks for;
 * UserService checks that they may create it.
 */
public record StaffCreateRequestDto(String fullName, String email, String password, UserType userType,
                                    Long supervisorId) {

    public StaffCreateRequestDto {
        fullName = Texts.trim(fullName);
        email = Texts.email(email);
        password = Texts.orEmpty(password);
    }

    /** Without the password, so it can't end up in a log. */
    @Override
    public String toString() {
        return "StaffCreateRequestDto[email=" + email + ", userType=" + userType + "]";
    }
}
