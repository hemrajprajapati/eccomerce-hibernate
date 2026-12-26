package com.ecommerce.util;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import jakarta.servlet.http.HttpServletRequest;
import org.json.JSONObject;

import com.ecommerce.common.config.AppConfig;
import com.ecommerce.models.auth.AuthProvider;

/**
 * Facebook Login (OAuth 2.0 authorization-code flow).
 * Settings, from environment variables or .env, read once at startup:
 * FACEBOOK_APP_ID, FACEBOOK_APP_SECRET, FACEBOOK_REDIRECT_URI (optional).
 */
public final class FacebookConfig {

    public static final String GRAPH_VERSION = "v20.0";
    static final String DIALOG_URL = "https://www.facebook.com/" + GRAPH_VERSION + "/dialog/oauth";
    static final String TOKEN_URL = "https://graph.facebook.com/" + GRAPH_VERSION + "/oauth/access_token";
    static final String ME_URL = "https://graph.facebook.com/" + GRAPH_VERSION + "/me";
    static final String SCOPE = "email,public_profile";

    private static final String APP_ID = AppConfig.get("FACEBOOK_APP_ID", null);
    private static final String APP_SECRET = AppConfig.get("FACEBOOK_APP_SECRET", null);

    private FacebookConfig() {
    }

    public static String appId() { return APP_ID; }
    static String appSecret() { return APP_SECRET; }

    public static boolean isConfigured() {
        return appId() != null && appSecret() != null;
    }

    public static String redirectUri(HttpServletRequest _request) {
        return OAuthSettings.redirectUri("FACEBOOK_REDIRECT_URI", "/facebook-callback", _request);
    }

    /** URL of Facebook's login dialog. */
    public static String authorizationUrl(HttpServletRequest _request, String state) {
        Map<String, String> _params = new LinkedHashMap<>();
        _params.put("client_id", appId());
        _params.put("redirect_uri", redirectUri(_request));
        _params.put("state", state);
        _params.put("scope", SCOPE);
        _params.put("response_type", "code");
        return DIALOG_URL + "?" + OAuthSettings.query(_params);
    }

    /** Exchanges the code for an access token, then reads id, name and email from /me. */
    public static OAuthProfile fetchProfile(String code, HttpServletRequest _request) throws OAuthException {
        Map<String, String> _params = new LinkedHashMap<>();
        _params.put("client_id", appId());
        _params.put("client_secret", appSecret());
        _params.put("redirect_uri", redirectUri(_request));
        _params.put("code", code);
        JSONObject tokenJson = OAuthSettings.sendForJson(
                OAuthSettings.request(TOKEN_URL + "?" + OAuthSettings.query(_params)).GET().build());
        String token = tokenJson.optString("access_token", null);
        if (token == null || token.isBlank()) {
            throw new OAuthException("Facebook did not return an access token.");
        }

        Map<String, String> _query = new LinkedHashMap<>();
        _query.put("fields", "id,name,email");
        _query.put("access_token", token);
        _query.put("appsecret_proof", hmacSha256(appSecret(), token)); // proves the call comes from this server
        JSONObject _profile = OAuthSettings.sendForJson(
                OAuthSettings.request(ME_URL + "?" + OAuthSettings.query(_query)).GET().build());

        String id = _profile.optString("id", null);
        if (id == null || id.isBlank()) {
            throw new OAuthException("Facebook did not return a user ID.");
        }
        String email = _profile.optString("email", null);
        // Facebook only returns an email address the user has confirmed with Facebook.
        return new OAuthProfile(AuthProvider.FACEBOOK, id, _profile.optString("name", null),
                email == null || email.isBlank() ? null : email, email != null && !email.isBlank());
    }

    private static String hmacSha256(String key, String data) throws OAuthException {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException _exception) {
            throw new OAuthException("Could not sign the Facebook request.", _exception);
        }
    }
}
