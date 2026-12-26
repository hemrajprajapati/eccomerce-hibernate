package com.ecommerce.util;

import java.io.IOException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.json.JSONException;
import org.json.JSONObject;

import com.ecommerce.common.config.AppConfig;

/**
 * Minimal Razorpay Standard Checkout integration (no SDK): create an order, verify the payment signature.
 *
 * <p>Keys come from RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET (environment variables or .env,
 * read once at startup). Use test-mode keys (rzp_test_...) from the
 * Razorpay dashboard while developing; no real money moves in test mode.</p>
 *
 * <p>Flow: our server creates a Razorpay order for the exact amount, the browser opens Razorpay
 * Checkout for that order, and on success Razorpay returns payment_id + signature. The signature is
 * HMAC-SHA256(order_id + "|" + payment_id) with the key secret, so only a genuine payment for
 * <em>our</em> order (and therefore our amount) passes {@link #verifySignature}.</p>
 */
public final class RazorpayClient {

    private static final String API = "https://api.razorpay.com/v1";

    private static final String KEY_ID = AppConfig.get("RAZORPAY_KEY_ID", null);
    private static final String KEY_SECRET = AppConfig.get("RAZORPAY_KEY_SECRET", null);
    private static final String WEBHOOK_SECRET = AppConfig.get("RAZORPAY_WEBHOOK_SECRET", null);

    private RazorpayClient() {
    }

    public static boolean isConfigured() {
        return keyId() != null && keySecret() != null;
    }

    /** Public key id, safe to send to the browser. */
    public static String keyId() {
        return KEY_ID;
    }

    public static boolean isTestMode() {
        String id = keyId();
        return id != null && id.startsWith("rzp_test_");
    }

    private static String keySecret() {
        return KEY_SECRET;
    }

    /**
     * Creates a Razorpay order and returns its id (order_...).
     *
     * @param amountPaise amount in the smallest unit (paise); at least 100
     * @param receipt     our reference, max 40 chars, e.g. "shopease-order-12"
     */
    public static String createOrder(long amountPaise, String receipt, long ourOrderId) throws PaymentException {
        if (!isConfigured()) {
            throw new PaymentException("Online payment is not configured. Set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET.");
        }
        JSONObject body = new JSONObject()
                .put("amount", amountPaise)
                .put("currency", "INR")
                .put("receipt", receipt)
                .put("notes", new JSONObject().put("shopease_order_id", String.valueOf(ourOrderId)));
        HttpRequest request = OAuthSettings.request(API + "/orders")
                .header("Authorization", "Basic " + basicAuth())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        try {
            HttpResponse<String> response = OAuthSettings.HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            JSONObject json = new JSONObject(response.body());
            if (response.statusCode() != 200) {
                JSONObject _error = json.optJSONObject("error");
                String _message = _error == null ? "HTTP " + response.statusCode() : _error.optString("description", "unknown error");
                throw new PaymentException("Razorpay rejected the order: " + _message);
            }
            return json.getString("id");
        } catch (IOException | JSONException _exception) {
            throw new PaymentException("Could not reach Razorpay. Please try again.", _exception);
        } catch (InterruptedException _exception) {
            Thread.currentThread().interrupt();
            throw new PaymentException("Interrupted while contacting Razorpay.", _exception);
        }
    }

    /** A captured (successful) payment as reported by Razorpay's API. */
    public record CapturedPayment(String paymentId, long amountPaise) {
    }

    /**
     * Asks Razorpay whether the order has a captured payment (e.g. the customer paid but closed the
     * browser before returning). Returns null if there is none. Used where webhooks can't reach us
     * (localhost) and as a safety net when a pending online order is viewed.
     */
    public static CapturedPayment findCapturedPayment(String razorpayOrderId) throws PaymentException {
        if (!isConfigured()) {
            throw new PaymentException("Online payment is not configured.");
        }
        HttpRequest request = OAuthSettings.request(API + "/orders/" + OAuthSettings.enc(razorpayOrderId) + "/payments")
                .header("Authorization", "Basic " + basicAuth())
                .GET()
                .build();
        try {
            HttpResponse<String> response = OAuthSettings.HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new PaymentException("Razorpay status check failed: HTTP " + response.statusCode());
            }
            var items = new JSONObject(response.body()).optJSONArray("items");
            if (items == null) return null;
            for (int _index = 0; _index < items.length(); _index++) {
                JSONObject _payment = items.getJSONObject(_index);
                if ("captured".equals(_payment.optString("status")) && "INR".equals(_payment.optString("currency"))) {
                    return new CapturedPayment(_payment.getString("id"), _payment.getLong("amount"));
                }
            }
            return null;
        } catch (IOException | JSONException _exception) {
            throw new PaymentException("Could not reach Razorpay.", _exception);
        } catch (InterruptedException _exception) {
            Thread.currentThread().interrupt();
            throw new PaymentException("Interrupted while contacting Razorpay.", _exception);
        }
    }

    public static boolean isWebhookConfigured() {
        return WEBHOOK_SECRET != null;
    }

    /**
     * Checks the X-Razorpay-Signature header of a webhook: HMAC-SHA256 of the raw request body with the
     * webhook secret (set when creating the webhook in the dashboard; not the API key secret).
     */
    public static boolean verifyWebhook(byte[] body, String signature) {
        if (WEBHOOK_SECRET == null || signature == null) return false;
        return hmacMatches(WEBHOOK_SECRET, body, signature);
    }

    /** True only if the signature is Razorpay's HMAC-SHA256 of "orderId|paymentId" with our key secret. */
    public static boolean verifySignature(String razorpayOrderId, String paymentId, String signature) {
        String secret = keySecret();
        if (secret == null || razorpayOrderId == null || paymentId == null || signature == null) {
            return false;
        }
        return hmacMatches(secret, (razorpayOrderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8), signature);
    }

    private static boolean hmacMatches(String secret, byte[] data, String hexSignature) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = mac.doFinal(data);
            byte[] actual = HexFormat.of().parseHex(hexSignature.trim());
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException _exception) {
            return false; // not hex
        } catch (GeneralSecurityException _exception) {
            throw new IllegalStateException("HmacSHA256 unavailable", _exception);
        }
    }

    private static String basicAuth() {
        return Base64.getEncoder().encodeToString((keyId() + ":" + keySecret()).getBytes(StandardCharsets.UTF_8));
    }

    public static class PaymentException extends Exception {
        public PaymentException(String message) {
            super(message);
        }

        public PaymentException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
