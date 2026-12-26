package com.ecommerce.controllers.common;

/** The request body could not be read. ErrorFilter answers 400; the message is safe to show. */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
