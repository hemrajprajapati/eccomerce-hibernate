package com.ecommerce.util;

import java.io.IOException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Sends SMS (used for checkout OTPs) through Twilio's Messages API.
 *
 * <p>Settings: TWILIO_ACCOUNT_SID, TWILIO_AUTH_TOKEN, TWILIO_FROM_NUMBER (E.164, e.g. +15005550006).
 * A Twilio trial account can only text numbers verified in its console.</p>
 *
 * <p>Without these settings the app runs in <b>development mode</b>: the message is written to the
 * server log and {@link #isDevMode()} is true, so the checkout page can show the OTP on screen.
 * Never run a public site in development mode.</p>
 */
public final class SmsService {

    private static final Logger LOG = Logger.getLogger(SmsService.class.getName());

    private SmsService() {
    }

    public static boolean isDevMode() {
        return OAuthSettings.get("TWILIO_ACCOUNT_SID") == null
                || OAuthSettings.get("TWILIO_AUTH_TOKEN") == null
                || OAuthSettings.get("TWILIO_FROM_NUMBER") == null;
    }

    /** Sends a text to an Indian mobile number (10 digits, no prefix). Returns false if it could not be sent. */
    public static boolean send(String mobile10, String text) {
        String to = "+91" + mobile10;
        if (isDevMode()) {
            LOG.info("[DEV MODE: SMS not sent] To " + to + ": " + text);
            return true;
        }
        String sid = OAuthSettings.get("TWILIO_ACCOUNT_SID");
        String auth = Base64.getEncoder().encodeToString(
                (sid + ":" + OAuthSettings.get("TWILIO_AUTH_TOKEN")).getBytes(StandardCharsets.UTF_8));
        String form = OAuthSettings.query(Map.of(
                "To", to,
                "From", OAuthSettings.get("TWILIO_FROM_NUMBER"),
                "Body", text));
        HttpRequest request = OAuthSettings.request(
                        "https://api.twilio.com/2010-04-01/Accounts/" + OAuthSettings.enc(sid) + "/Messages.json")
                .header("Authorization", "Basic " + auth)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        try {
            HttpResponse<String> response = OAuthSettings.HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                LOG.warning("Twilio SMS to " + to + " failed: HTTP " + response.statusCode() + " " + response.body());
                return false;
            }
            return true;
        } catch (IOException e) {
            LOG.warning("Twilio SMS to " + to + " failed: " + e.getMessage());
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
