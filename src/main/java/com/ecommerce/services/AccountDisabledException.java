package com.ecommerce.services;

/** The sign-in details are right, but an administrator has deactivated the account. */
public class AccountDisabledException extends ValidationException {

    public static final String MESSAGE = "Your account has been deactivated. Please contact an administrator.";

    public AccountDisabledException() {
        super(MESSAGE);
    }
}
