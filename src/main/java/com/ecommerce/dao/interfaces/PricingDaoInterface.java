package com.ecommerce.dao.interfaces;

import com.ecommerce.models.product.PricingSettings;

/** Reads and writes the single pricing_settings row. */
public interface PricingDaoInterface {

    /** Null if the row has not been created yet. */
    PricingSettings find();

    void save(PricingSettings settings);
}
