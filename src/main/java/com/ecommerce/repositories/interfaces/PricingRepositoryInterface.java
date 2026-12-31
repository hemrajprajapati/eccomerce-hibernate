package com.ecommerce.repositories.interfaces;

import java.util.Optional;

import com.ecommerce.models.product.PricingSettings;

/** The stored pricing rules. */
public interface PricingRepositoryInterface {

    Optional<PricingSettings> find();

    /** Saves the settings and returns them as stored. */
    PricingSettings save(PricingSettings settings);
}
