package com.ecommerce.util;

import java.math.BigDecimal;

/**
 * B2C pricing rules (BigDecimal only). Override with environment variables / -D properties:
 * GST_RATE (default 0.18), FREE_DELIVERY_ABOVE (default 500), DELIVERY_FEE (default 40),
 * COD_MAX_AMOUNT (default 50000).
 * Prices are shown exclusive of GST; GST is added on top in the cart and order summary.
 */
public final class PricingConfig {

    public static final BigDecimal GST_RATE = decimal("GST_RATE", "0.18");
    /** Orders whose subtotal is ABOVE this amount get free delivery. */
    public static final BigDecimal FREE_DELIVERY_ABOVE = decimal("FREE_DELIVERY_ABOVE", "500.00");
    public static final BigDecimal DELIVERY_FEE = decimal("DELIVERY_FEE", "40.00");
    /** Largest order total (incl. GST and delivery) that may be paid by Cash on Delivery. */
    public static final BigDecimal COD_MAX_AMOUNT = decimal("COD_MAX_AMOUNT", "50000.00");
    /** Most units of one product per order line. */
    public static final int MAX_QTY_PER_ITEM = 99;

    private PricingConfig() {
    }

    private static BigDecimal decimal(String key, String fallback) {
        String v = System.getenv(key);
        if (v == null || v.isBlank()) v = System.getProperty(key);
        try {
            return new BigDecimal(v == null || v.isBlank() ? fallback : v.trim());
        } catch (NumberFormatException e) {
            return new BigDecimal(fallback);
        }
    }
}
