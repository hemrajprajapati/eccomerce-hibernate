package com.ecommerce.util;

import com.ecommerce.model.AuthProvider;
import jakarta.servlet.http.HttpServletRequest;
import org.json.JSONObject;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Facebook Login (OAuth 2.0 authorization-code flow).
 * Settings: FACEBOOK_APP_ID, FACEBOOK_APP_SECRET, FACEBOOK_REDIRECT_URI (optional).
 */
public final class FacebookConfig {

    public static final String GRAPH_VERSION = "v20.0";
    static final String DIALOG_URL = "https://www.facebook.com/" + GRAPH_VERSION + "/dialog/oauth";
    static final String TOKEN_URL = "https://graph.facebook.com/" + GRAPH_VERSION + "/oauth/access_token";
    static final String ME_URL = "https://graph.facebook.com/" + GRAPH_VERSION + "/me";
    static final String SCOPE = "email,public_profile";

    private FacebookConfig() {
    }

    public static String appId() { return OAuthSettings.get("FACEBOOK_APP_ID"); }
    static String appSecret() { return OAuthSettings.get("FACEBOOK_APP_SECRET"); }

    public static boolean isConfigured() {
        return appId() != null && appSecret() != null;
    }

    public static String redirectUri(HttpServletRequest req) {
        return OAuthSettings.redirectUri("FACEBOOK_REDIRECT_URI", "/facebook-callback", req);
    }

    /** URL of Facebook's login dialog. */
    public static String authorizationUrl(HttpServletRequest req, String state) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("client_id", appId());
        p.put("redirect_uri", redirectUri(req));
        p.put("state", state);
        p.put("scope", SCOPE);
        p.put("response_type", "code");
        return DIALOG_URL + "?" + OAuthSettings.query(p);
    }

    /** Exchanges the code for an access token, then reads id, name and email from /me. */
    public static OAuthProfile fetchProfile(String code, HttpServletRequest req) throws OAuthException {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("client_id", appId());
        p.put("client_secret", appSecret());
        p.put("redirect_uri", redirectUri(req));
        p.put("code", code);
        JSONObject tokenJson = OAuthSettings.sendForJson(
                OAuthSettings.request(TOKEN_URL + "?" + OAuthSettings.query(p)).GET().build());
        String token = tokenJson.optString("access_token", null);
        if (token == null || token.isBlank()) {
            throw new OAuthException("Facebook did not return an access token.");
        }

        Map<String, String> q = new LinkedHashMap<>();
        q.put("fields", "id,name,email");
        q.put("access_token", token);
        q.put("appsecret_proof", hmacSha256(appSecret(), token)); // proves the call comes from this server
        JSONObject me = OAuthSettings.sendForJson(
                OAuthSettings.request(ME_URL + "?" + OAuthSettings.query(q)).GET().build());

        String id = me.optString("id", null);
        if (id == null || id.isBlank()) {
            throw new OAuthException("Facebook did not return a user ID.");
        }
        String email = me.optString("email", null);
        // Facebook only returns an email address the user has confirmed with Facebook.
        return new OAuthProfile(AuthProvider.FACEBOOK, id, me.optString("name", null),
                email == null || email.isBlank() ? null : email, email != null && !email.isBlank());
    }

    private static String hmacSha256(String key, String data) throws OAuthException {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new OAuthException("Could not sign the Facebook request.", e);
        }
    }
}
