package com.ecommerce.services;

import java.util.Map;

/** The request was refused because of what the user sent. The messages are safe to show to them. */
public class ValidationException extends Exception {

    private final transient Map<String, String> errors;

    public ValidationException(String message) {
        this(message, Map.of());
    }

    /** @param errors field name to problem */
    public ValidationException(String message, Map<String, String> errors) {
        super(message);
        this.errors = errors;
    }

    /** Problems per field; empty if {@link #getMessage()} says it all. */
    public Map<String, String> getErrors() {
        return errors;
    }
}
