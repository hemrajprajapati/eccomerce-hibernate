package com.ecommerce.dto.product;

import com.ecommerce.models.product.PricingSettings;

/** The pricing rules as text, ready for the form fields: also used to show again what the admin typed. */
public final class PricingResponseDto {

    private final String gstPercent;
    private final String deliveryFee;
    private final String freeDeliveryAbove;
    private final String codMaxAmount;
    private final String maxQtyPerItem;

    private PricingResponseDto(String gstPercent, String deliveryFee, String freeDeliveryAbove,
                               String codMaxAmount, String maxQtyPerItem) {
        this.gstPercent = gstPercent;
        this.deliveryFee = deliveryFee;
        this.freeDeliveryAbove = freeDeliveryAbove;
        this.codMaxAmount = codMaxAmount;
        this.maxQtyPerItem = maxQtyPerItem;
    }

    public static PricingResponseDto fromEntity(PricingSettings _pricingSettings) {
        return new PricingResponseDto(
                _pricingSettings.getGstRate().movePointRight(2).stripTrailingZeros().toPlainString(),
                _pricingSettings.getDeliveryFee().toPlainString(),
                _pricingSettings.getFreeDeliveryAbove().toPlainString(),
                _pricingSettings.getCodMaxAmount().toPlainString(),
                String.valueOf(_pricingSettings.getMaxQtyPerItem()));
    }

    /** What the admin typed, unchanged. */
    public static PricingResponseDto fromRequest(PricingRequestDto _pricingRequestDto) {
        return new PricingResponseDto(_pricingRequestDto.gstPercent(), _pricingRequestDto.deliveryFee(),
                _pricingRequestDto.freeDeliveryAbove(), _pricingRequestDto.codMaxAmount(),
                _pricingRequestDto.maxQtyPerItem());
    }

    public String getGstPercent() { return gstPercent; }
    public String getDeliveryFee() { return deliveryFee; }
    public String getFreeDeliveryAbove() { return freeDeliveryAbove; }
    public String getCodMaxAmount() { return codMaxAmount; }
    public String getMaxQtyPerItem() { return maxQtyPerItem; }
}
