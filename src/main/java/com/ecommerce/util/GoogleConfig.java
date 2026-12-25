package com.ecommerce.util;

import com.ecommerce.model.AuthProvider;
import jakarta.servlet.http.HttpServletRequest;
import org.json.JSONObject;

import java.net.http.HttpRequest;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Google Sign-In (OpenID Connect authorization-code flow with PKCE).
 * Settings: GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET, GOOGLE_REDIRECT_URI (optional).
 */
public final class GoogleConfig {

    static final String AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth";
    static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    static final String USERINFO_URL = "https://openidconnect.googleapis.com/v1/userinfo";
    static final String SCOPE = "openid email profile";

    private GoogleConfig() {
    }

    public static String clientId() { return OAuthSettings.get("GOOGLE_CLIENT_ID"); }
    static String clientSecret() { return OAuthSettings.get("GOOGLE_CLIENT_SECRET"); }

    public static boolean isConfigured() {
        return clientId() != null && clientSecret() != null;
    }

    public static String redirectUri(HttpServletRequest req) {
        return OAuthSettings.redirectUri("GOOGLE_REDIRECT_URI", "/google-callback", req);
    }

    /** URL of Google's consent screen. codeChallenge is the PKCE S256 challenge. */
    public static String authorizationUrl(HttpServletRequest req, String state, String codeChallenge) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("client_id", clientId());
        p.put("redirect_uri", redirectUri(req));
        p.put("response_type", "code");
        p.put("scope", SCOPE);
        p.put("state", state);
        p.put("code_challenge", codeChallenge);
        p.put("code_challenge_method", "S256");
        p.put("prompt", "select_account");
        return AUTH_URL + "?" + OAuthSettings.query(p);
    }

    /**
     * Exchanges the code (with the PKCE verifier) for an access token, then reads the user's
     * identity from Google's userinfo endpoint over TLS (so no local JWT verification is needed).
     */
    public static OAuthProfile fetchProfile(String code, String codeVerifier, HttpServletRequest req)
            throws OAuthException {
        Map<String, String> form = new LinkedHashMap<>();
        form.put("code", code);
        form.put("client_id", clientId());
        form.put("client_secret", clientSecret());
        form.put("redirect_uri", redirectUri(req));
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
        String sub = info.optString("sub", null);
        if (sub == null || sub.isBlank()) {
            throw new OAuthException("Google did not return a user ID.");
        }
        String email = info.optString("email", null);
        return new OAuthProfile(AuthProvider.GOOGLE, sub, info.optString("name", null),
                email == null || email.isBlank() ? null : email, info.optBoolean("email_verified", false));
    }
}
