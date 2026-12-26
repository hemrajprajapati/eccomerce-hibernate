package com.ecommerce.dto.auth;

/** Answer of /otp/send and /otp/verify, read by js/app.js. */
public final class OtpResponseDto {

    private final boolean ok;
    private final String message;
    private final Long retryAfter;
    private final String devCode;

    /**
     * @param retryAfter seconds until a new code can be requested, or null
     * @param devCode    the code itself, only when no SMS provider is configured; otherwise null
     */
    public OtpResponseDto(boolean ok, String message, Long retryAfter, String devCode) {
        this.ok = ok;
        this.message = message;
        this.retryAfter = retryAfter;
        this.devCode = devCode;
    }

    public OtpResponseDto(boolean ok, String message) {
        this(ok, message, null, null);
    }

    public boolean isOk() { return ok; }
    public String getMessage() { return message; }
    public Long getRetryAfter() { return retryAfter; }
    public String getDevCode() { return devCode; }
}
