package com.ecommerce.dto.common;

import java.util.Map;

/** Outcome of an action for JSON clients. Fields that are null are left out of the JSON. */
public final class MessageResponseDto {

    private final boolean ok;
    private final String message;
    private final String location;
    private final Map<String, String> errors;

    private MessageResponseDto(boolean ok, String message, String location, Map<String, String> errors) {
        this.ok = ok;
        this.message = message;
        this.location = location;
        this.errors = errors;
    }

    /** @param location the page a browser would be sent to next */
    public static MessageResponseDto done(String message, String location) {
        return new MessageResponseDto(true, message, location, null);
    }

    public static MessageResponseDto failed(String message) {
        return new MessageResponseDto(false, message, null, null);
    }

    /** @param errors field name to problem; may be empty */
    public static MessageResponseDto invalid(String message, Map<String, String> errors) {
        if (errors.isEmpty()) {
            return failed(message);
        } else {
            return new MessageResponseDto(false, message, null, errors);
        }
    }

    public boolean isOk() { return ok; }
    public String getMessage() { return message; }
    public String getLocation() { return location; }
    public Map<String, String> getErrors() { return errors; }
}
