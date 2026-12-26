package com.ecommerce.services;

/** A cart rule was broken (e.g. not enough stock). The message is safe to show to the shopper. */
public class CartException extends Exception {
    public CartException(String message) {
        super(message);
    }
}
