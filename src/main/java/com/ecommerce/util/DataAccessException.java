package com.ecommerce.util;

/** A database query or save failed. The message is for logs, not for users; the cause is Hibernate's exception. */
public class DataAccessException extends RuntimeException {
    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
