package com.ecommerce.dto.payment;

/** Answer to a webhook that was handled or deliberately ignored; shown in Razorpay's webhook log. */
public final class WebhookResponseDto {

    private final String result;

    public WebhookResponseDto(String result) {
        this.result = result;
    }

    public String getStatus() { return "ok"; }
    public String getResult() { return result; }
}
