package com.ecommerce.util;

import jakarta.servlet.http.HttpServletRequest;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Collectors;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Shared OAuth helpers: settings lookup and JSON-over-HTTPS calls with java.net.http.HttpClient.
 * Each setting is read from an environment variable, then a -D system property,
 * then oauth.properties on the classpath. Keep client secrets in environment variables.
 */
public final class OAuthSettings {

    private static final Properties FILE = load();

    static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private OAuthSettings() {
    }

    public static String get(String key) {
        String v = System.getenv(key);
        if (v == null || v.isBlank()) v = System.getProperty(key);
        if (v == null || v.isBlank()) v = FILE.getProperty(key);
        return v == null || v.isBlank() ? null : v.trim();
    }

    /**
     * The configured redirect URI, or {scheme}://{host}[:port]{contextPath}{path} from the request.
     * It must be identical in the login redirect and the token exchange, and registered with the provider.
     */
    public static String redirectUri(String configKey, String path, HttpServletRequest req) {
        String configured = get(configKey);
        if (configured != null) {
            return configured;
        }
        StringBuilder sb = new StringBuilder().append(req.getScheme()).append("://").append(req.getServerName());
        int port = req.getServerPort();
        boolean defaultPort = ("http".equals(req.getScheme()) && port == 80) || ("https".equals(req.getScheme()) && port == 443);
        if (!defaultPort) {
            sb.append(':').append(port);
        }
        return sb.append(req.getContextPath()).append(path).toString();
    }

    public static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    public static String query(Map<String, String> params) {
        return params.entrySet().stream()
                .map(e -> enc(e.getKey()) + "=" + enc(e.getValue()))
                .collect(Collectors.joining("&"));
    }

    /** Sends the request and returns the JSON body; non-200 or an "error" member becomes an OAuthException. */
    static JSONObject sendForJson(HttpRequest request) throws OAuthException {
        try {
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            JSONObject json = new JSONObject(response.body());
            if (response.statusCode() != 200 || json.has("error")) {
                Object err = json.opt("error");
                String msg = err instanceof JSONObject o ? o.optString("message", "unknown error")
                        : err != null ? err + ": " + json.optString("error_description", "")
                        : "HTTP " + response.statusCode();
                throw new OAuthException("Provider API error: " + msg);
            }
            return json;
        } catch (IOException | JSONException e) {
            throw new OAuthException("Could not reach the identity provider.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new OAuthException("Interrupted while calling the identity provider.", e);
        }
    }

    static HttpRequest.Builder request(String url) {
        return HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json");
    }

    private static Properties load() {
        Properties p = new Properties();
        try (InputStream in = OAuthSettings.class.getClassLoader().getResourceAsStream("oauth.properties")) {
            if (in != null) {
                p.load(in);
            }
        } catch (IOException ignored) {
            // optional file
        }
        return p;
    }
}
