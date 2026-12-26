package com.ecommerce.dto.common;

/** Clean-up of text sent by a client, used by the request DTOs. */
public final class Texts {

    private Texts() {
    }

    /** The text unchanged, or "" for null. */
    public static String orEmpty(String _text) {
        if (_text == null) {
            return "";
        } else {
            return _text;
        }
    }

    public static String trim(String _text) {
        return orEmpty(_text).trim();
    }

    public static String email(String _text) {
        return trim(_text).toLowerCase();
    }
}
