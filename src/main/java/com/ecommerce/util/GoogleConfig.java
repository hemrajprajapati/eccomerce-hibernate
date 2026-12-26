package com.ecommerce.util;

import java.net.http.HttpRequest;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import org.json.JSONObject;

import com.ecommerce.common.config.AppConfig;
import com.ecommerce.models.auth.AuthProvider;

/**
 * Google Sign-In (OpenID Connect authorization-code flow with PKCE).
 * Settings, from environment variables or .env, read once at startup:
 * GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET, GOOGLE_REDIRECT_URI (optional).
 */
public final class GoogleConfig {

    static final String AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth";
    static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    static final String USERINFO_URL = "https://openidconnect.googleapis.com/v1/userinfo";
    static final String SCOPE = "openid email profile";

    private static final String CLIENT_ID = AppConfig.get("GOOGLE_CLIENT_ID", null);
    private static final String CLIENT_SECRET = AppConfig.get("GOOGLE_CLIENT_SECRET", null);

    private GoogleConfig() {
    }

    public static String clientId() { return CLIENT_ID; }
    static String clientSecret() { return CLIENT_SECRET; }

    public static boolean isConfigured() {
        return clientId() != null && clientSecret() != null;
    }

    public static String redirectUri(HttpServletRequest _request) {
        return OAuthSettings.redirectUri("GOOGLE_REDIRECT_URI", "/google-callback", _request);
    }

    /** URL of Google's consent screen. codeChallenge is the PKCE S256 challenge. */
    public static String authorizationUrl(HttpServletRequest _request, String state, String codeChallenge) {
        Map<String, String> _params = new LinkedHashMap<>();
        _params.put("client_id", clientId());
        _params.put("redirect_uri", redirectUri(_request));
        _params.put("response_type", "code");
        _params.put("scope", SCOPE);
        _params.put("state", state);
        _params.put("code_challenge", codeChallenge);
        _params.put("code_challenge_method", "S256");
        _params.put("prompt", "select_account");
        return AUTH_URL + "?" + OAuthSettings.query(_params);
    }

    /**
     * Exchanges the code (with the PKCE verifier) for an access token, then reads the user's
     * identity from Google's userinfo endpoint over TLS (so no local JWT verification is needed).
     */
    public static OAuthProfile fetchProfile(String code, String codeVerifier, HttpServletRequest _request)
            throws OAuthException {
        Map<String, String> form = new LinkedHashMap<>();
        form.put("code", code);
        form.put("client_id", clientId());
        form.put("client_secret", clientSecret());
        form.put("redirect_uri", redirectUri(_request));
        form.put("grant_type", "authorization_code");
        form.put("code_verifier", codeVerifier);
        JSONObject tokenJson = OAuthSettings.sendForJson(OAuthSettings.request(TOKEN_URL)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(OAuthSettings.query(form)))
                .build());
        String token = tokenJson.optString("access_token", null);
        if (token == null || token.isBlank()) {
            throw new OAuthException("Google did not return an access token.");
        }

        JSONObject info = OAuthSettings.sendForJson(OAuthSettings.request(USERINFO_URL)
                .header("Authorization", "Bearer " + token)
                .GET()
                .build());
        String _subject = info.optString("sub", null);
        if (_subject == null || _subject.isBlank()) {
            throw new OAuthException("Google did not return a user ID.");
        }
        String email = info.optString("email", null);
        return new OAuthProfile(AuthProvider.GOOGLE, _subject, info.optString("name", null),
                email == null || email.isBlank() ? null : email, info.optBoolean("email_verified", false));
    }
}
