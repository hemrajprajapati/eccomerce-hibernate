package com.ecommerce.models.product;

import com.ecommerce.models.common.BaseEntity;

import java.math.BigDecimal;

import jakarta.persistence.*;

/** The single row (id 1) of pricing_settings: the store's pricing rules, edited on /admin/pricing. */
@Entity
@Table(name = "pricing_settings")
public class PricingSettings extends BaseEntity {

    public static final long ID = 1L;

    @Id
    private Long id = ID;

    /** Fraction, e.g. 0.1800 for 18%. */
    @Column(name = "gst_rate", nullable = false, precision = 5, scale = 4)
    private BigDecimal gstRate;

    /** Orders whose subtotal is ABOVE this amount get free delivery. */
    @Column(name = "free_delivery_above", nullable = false, precision = 10, scale = 2)
    private BigDecimal freeDeliveryAbove;

    @Column(name = "delivery_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal deliveryFee;

    /** Largest order total (incl. GST and delivery) that may be paid by Cash on Delivery. */
    @Column(name = "cod_max_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal codMaxAmount;

    /** Most units of one product per order line. */
    @Column(name = "max_qty_per_item", nullable = false)
    private int maxQtyPerItem;

    protected PricingSettings() {
    }

    public PricingSettings(BigDecimal gstRate, BigDecimal freeDeliveryAbove, BigDecimal deliveryFee,
                           BigDecimal codMaxAmount, int maxQtyPerItem) {
        this.gstRate = gstRate;
        this.freeDeliveryAbove = freeDeliveryAbove;
        this.deliveryFee = deliveryFee;
        this.codMaxAmount = codMaxAmount;
        this.maxQtyPerItem = maxQtyPerItem;
    }

    public BigDecimal getGstRate() { return gstRate; }
    public BigDecimal getFreeDeliveryAbove() { return freeDeliveryAbove; }
    public BigDecimal getDeliveryFee() { return deliveryFee; }
    public BigDecimal getCodMaxAmount() { return codMaxAmount; }
    public int getMaxQtyPerItem() { return maxQtyPerItem; }
}
