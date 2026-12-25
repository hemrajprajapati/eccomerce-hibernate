package com.ecommerce.util;

/** A failure while talking to Facebook or Google. The message is for logs, not for users. */
public class OAuthException extends Exception {
    public OAuthException(String message) {
        super(message);
    }

    public OAuthException(String message, Throwable cause) {
        super(message, cause);
    }
}
