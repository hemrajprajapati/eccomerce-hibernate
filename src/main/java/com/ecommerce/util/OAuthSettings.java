package com.ecommerce.util;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import org.json.JSONException;
import org.json.JSONObject;

import com.ecommerce.common.config.AppConfig;

/**
 * Shared OAuth helpers: redirect URIs and JSON-over-HTTPS calls with java.net.http.HttpClient.
 * Settings are read through {@link AppConfig} (environment variables, then .env).
 */
public final class OAuthSettings {

    static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private OAuthSettings() {
    }

    /**
     * The configured redirect URI, or {scheme}://{host}[:port]{contextPath}{path} from the request.
     * It must be identical in the login redirect and the token exchange, and registered with the provider.
     */
    public static String redirectUri(String configKey, String path, HttpServletRequest _request) {
        String configured = AppConfig.get(configKey, null);
        if (configured != null) {
            return configured;
        }
        StringBuilder _builder = new StringBuilder().append(_request.getScheme()).append("://").append(_request.getServerName());
        int port = _request.getServerPort();
        boolean defaultPort = ("http".equals(_request.getScheme()) && port == 80)
                || ("https".equals(_request.getScheme()) && port == 443);
        if (!defaultPort) {
            _builder.append(':').append(port);
        }
        return _builder.append(_request.getContextPath()).append(path).toString();
    }

    public static String enc(String _text) {
        return URLEncoder.encode(_text, StandardCharsets.UTF_8);
    }

    public static String query(Map<String, String> params) {
        return params.entrySet().stream()
                .map(_entry -> enc(_entry.getKey()) + "=" + enc(_entry.getValue()))
                .collect(Collectors.joining("&"));
    }

    /** Sends the request and returns the JSON body; non-200 or an "error" member becomes an OAuthException. */
    static JSONObject sendForJson(HttpRequest request) throws OAuthException {
        try {
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            JSONObject json = new JSONObject(response.body());
            if (response.statusCode() != 200 || json.has("error")) {
                Object _error = json.opt("error");
                String _message = _error instanceof JSONObject _errorObject ? _errorObject.optString("message", "unknown error")
                        : _error != null ? _error + ": " + json.optString("error_description", "")
                        : "HTTP " + response.statusCode();
                throw new OAuthException("Provider API error: " + _message);
            }
            return json;
        } catch (IOException | JSONException _exception) {
            throw new OAuthException("Could not reach the identity provider.", _exception);
        } catch (InterruptedException _exception) {
            Thread.currentThread().interrupt();
            throw new OAuthException("Interrupted while calling the identity provider.", _exception);
        }
    }

    static HttpRequest.Builder request(String url) {
        return HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json");
    }
}
