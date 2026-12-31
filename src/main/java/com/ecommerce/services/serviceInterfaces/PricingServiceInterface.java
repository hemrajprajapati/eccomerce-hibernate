package com.ecommerce.services.serviceInterfaces;

import com.ecommerce.dto.product.PricingRequestDto;
import com.ecommerce.dto.product.PricingResponseDto;
import com.ecommerce.services.ValidationException;
import com.ecommerce.util.PricingConfig;

/** The store's pricing rules. Keeps {@link PricingConfig} (the in-memory copy) in step with the database. */
public interface PricingServiceInterface {

    /** The settings in force now. */
    PricingResponseDto current();

    /** Loads the stored settings into PricingConfig; saves the defaults first if there are none. */
    void loadOrSeed();

    /** Checks and saves the settings, then applies them. */
    PricingResponseDto save(PricingRequestDto _pricingRequestDto) throws ValidationException;
}
