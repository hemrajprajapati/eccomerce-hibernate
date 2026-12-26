package com.ecommerce.util;

import com.ecommerce.models.auth.AuthProvider;

/**
 * The identity a provider returned. email may be null; emailVerified says whether the provider
 * vouches that the user controls that address.
 */
public record OAuthProfile(AuthProvider provider, String id, String name, String email, boolean emailVerified) {
}
