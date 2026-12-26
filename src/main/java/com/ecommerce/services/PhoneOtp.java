package com.ecommerce.services;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;

import jakarta.servlet.http.HttpSession;

/**
 * One-time passwords that prove the customer owns the mobile number given at checkout.
 *
 * <p>State lives in the HTTP session: the number, a SHA-256 hash of the 6-digit code (never the code
 * itself), its expiry and the attempt counters. Limits: a code is valid for 5 minutes and allows
 * 5 wrong tries; a new code can be requested every 30 seconds, at most 5 per session.</p>
 */
public final class PhoneOtp implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final String ATTR = "phoneOtp";
    /** Session attribute holding the last number verified in this session. */
    public static final String VERIFIED_ATTR = "verifiedPhone";

    static final Duration VALIDITY = Duration.ofMinutes(5);
    static final Duration RESEND_AFTER = Duration.ofSeconds(30);
    static final int MAX_ATTEMPTS = 5;
    static final int MAX_SENDS = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private String phone;
    private String codeHash;
    private Instant expiresAt;
    private Instant lastSentAt;
    private int attempts;
    private int sends;

    /** Outcome of a request; {@code code} is set only when a new code was issued. */
    public record Result(boolean ok, String message, String code, long retryAfterSeconds) {
        static Result fail(String message) {
            return new Result(false, message, null, 0);
        }
    }

    private PhoneOtp() {
    }

    /** Issues a new code for the number, if the limits allow. The caller sends it by SMS. */
    public static synchronized Result issue(HttpSession session, String phone) {
        PhoneOtp otp = (PhoneOtp) session.getAttribute(ATTR);
        if (otp == null) {
            otp = new PhoneOtp();
        }
        Instant now = Instant.now();
        if (otp.lastSentAt != null && now.isBefore(otp.lastSentAt.plus(RESEND_AFTER))) {
            long wait = Duration.between(now, otp.lastSentAt.plus(RESEND_AFTER)).toSeconds() + 1;
            return new Result(false, "Please wait " + wait + " seconds before requesting a new OTP.", null, wait);
        }
        if (otp.sends >= MAX_SENDS) {
            return Result.fail("Too many OTP requests. Please try again later.");
        }
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        otp.phone = phone;
        otp.codeHash = hash(phone, code);
        otp.expiresAt = now.plus(VALIDITY);
        otp.lastSentAt = now;
        otp.attempts = 0;
        otp.sends++;
        session.setAttribute(ATTR, otp);
        return new Result(true, "OTP sent to +91 " + mask(phone) + ". It is valid for 5 minutes.", code,
                RESEND_AFTER.toSeconds());
    }

    /** Checks a code. On success the number is recorded as verified in the session. */
    public static synchronized Result verify(HttpSession session, String phone, String code) {
        PhoneOtp otp = (PhoneOtp) session.getAttribute(ATTR);
        if (otp == null || otp.codeHash == null || !otp.phone.equals(phone)) {
            return Result.fail("Request an OTP for this number first.");
        }
        if (Instant.now().isAfter(otp.expiresAt)) {
            otp.codeHash = null;
            session.setAttribute(ATTR, otp);
            return Result.fail("This OTP has expired. Please request a new one.");
        }
        if (otp.attempts >= MAX_ATTEMPTS) {
            return Result.fail("Too many wrong attempts. Please request a new OTP.");
        }
        String candidate;
        if (code == null) {
            candidate = "";
        } else {
            candidate = code.trim();
        }
        if (!candidate.matches("\\d{6}") || !MessageDigest.isEqual(
                otp.codeHash.getBytes(StandardCharsets.US_ASCII), hash(phone, candidate).getBytes(StandardCharsets.US_ASCII))) {
            otp.attempts++;
            session.setAttribute(ATTR, otp);
            int left = MAX_ATTEMPTS - otp.attempts;
            if (left > 0) {
                return Result.fail("Incorrect OTP. " + left + " attempt(s) left.");
            } else {
                return Result.fail("Too many wrong attempts. Please request a new OTP.");
            }
        }
        otp.codeHash = null; // single use
        session.setAttribute(ATTR, otp);
        session.setAttribute(VERIFIED_ATTR, phone);
        return new Result(true, "Mobile number verified.", null, 0);
    }

    /** "98•••••210" */
    public static String mask(String phone) {
        if (phone.length() < 10) {
            return phone;
        } else {
            return phone.substring(0, 2) + "•••••" + phone.substring(7);
        }
    }

    private static String hash(String phone, String code) {
        try {
            byte[] _digest = MessageDigest.getInstance("SHA-256")
                    .digest((phone + ":" + code).getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(_digest);
        } catch (NoSuchAlgorithmException _exception) {
            throw new IllegalStateException(_exception);
        }
    }
}
