package com.ecommerce.util;

import java.math.BigDecimal;

import com.ecommerce.common.config.AppConfig;
import com.ecommerce.models.product.PricingSettings;

/**
 * In-memory copy of the pricing_settings row. Loaded at startup and replaced whenever an admin
 * saves the Pricing page (PricingService). Until it is loaded, the defaults apply.
 *
 * <p>GST_RATE, FREE_DELIVERY_ABOVE, DELIVERY_FEE, COD_MAX_AMOUNT and MAX_QTY_PER_ITEM (environment
 * variables or .env) only fill the row the first time; after that the database value wins.
 * Prices are shown exclusive of GST; GST is added on top in the cart and order summary.</p>
 */
public final class PricingConfig {

    private static volatile PricingSettings current = defaults();

    private PricingConfig() {
    }

    /** The settings in force now. Keep the returned object while calculating, so one total never mixes two versions. */
    public static PricingSettings current() {
        return current;
    }

    public static void replace(PricingSettings settings) {
        current = settings;
    }

    public static PricingSettings defaults() {
        return new PricingSettings(
                decimal("GST_RATE", "0.18"),
                decimal("FREE_DELIVERY_ABOVE", "500.00"),
                decimal("DELIVERY_FEE", "40.00"),
                decimal("COD_MAX_AMOUNT", "50000.00"),
                decimal("MAX_QTY_PER_ITEM", "99").intValue());
    }

    private static BigDecimal decimal(String key, String fallback) {
        try {
            return new BigDecimal(AppConfig.get(key, fallback));
        } catch (NumberFormatException _exception) {
            return new BigDecimal(fallback);
        }
    }
}
