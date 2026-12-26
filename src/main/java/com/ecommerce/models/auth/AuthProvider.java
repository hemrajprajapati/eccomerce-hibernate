package com.ecommerce.models.auth;

/** How a user account was created / authenticates. */
public enum AuthProvider {
    /** Email + password stored (BCrypt-hashed) in this database. */
    LOCAL("Email & password"),
    /** Facebook OAuth 2.0 ("Continue with Facebook"). */
    FACEBOOK("Facebook"),
    /** Google OpenID Connect ("Continue with Google"). */
    GOOGLE("Google");

    private final String label;

    AuthProvider(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
