package com.ecommerce.services;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import com.ecommerce.dto.product.PricingRequestDto;
import com.ecommerce.dto.product.PricingResponseDto;
import com.ecommerce.models.product.PricingSettings;
import com.ecommerce.repositories.PricingRepository;
import com.ecommerce.repositories.interfaces.PricingRepositoryInterface;
import com.ecommerce.services.serviceInterfaces.PricingServiceInterface;
import com.ecommerce.util.PricingConfig;

/** {@link PricingServiceInterface} using the repositories. */
public class PricingService implements PricingServiceInterface {

    private static final String MAX_AMOUNT = "99999999.99"; // fits numeric(10,2)

    private final PricingRepositoryInterface pricingRepository;

    public PricingService() {
        this(new PricingRepository());
    }

    public PricingService(PricingRepositoryInterface pricingRepository) {
        this.pricingRepository = pricingRepository;
    }

    @Override
    public PricingResponseDto current() {
        return PricingResponseDto.fromEntity(PricingConfig.current());
    }

    @Override
    public void loadOrSeed() {
        Optional<PricingSettings> storedSettings = pricingRepository.find();

        if (storedSettings.isPresent()) {
            PricingConfig.replace(storedSettings.get());
        } else {
            PricingConfig.replace(pricingRepository.save(PricingConfig.defaults()));
        }
    }

    @Override
    public PricingResponseDto save(PricingRequestDto _pricingRequestDto) throws ValidationException {
        PricingConfig.replace(pricingRepository.save(toEntity(_pricingRequestDto)));
        return current();
    }

    private static PricingSettings toEntity(PricingRequestDto _pricingRequestDto) throws ValidationException {
        Map<String, String> errors = new LinkedHashMap<>();
        BigDecimal gstPercent = number(_pricingRequestDto.gstPercent(), "gstPercent", "GST", "0", "100", 2, errors);
        BigDecimal deliveryFee = number(_pricingRequestDto.deliveryFee(), "deliveryFee", "Delivery fee",
                "0", MAX_AMOUNT, 2, errors);
        BigDecimal freeDeliveryAbove = number(_pricingRequestDto.freeDeliveryAbove(), "freeDeliveryAbove",
                "Free delivery above", "0", MAX_AMOUNT, 2, errors);
        BigDecimal codMaxAmount = number(_pricingRequestDto.codMaxAmount(), "codMaxAmount", "Cash on Delivery limit",
                "0", MAX_AMOUNT, 2, errors);
        BigDecimal maxQtyPerItem = number(_pricingRequestDto.maxQtyPerItem(), "maxQtyPerItem", "Maximum quantity",
                "1", "999", 0, errors);
        if (!errors.isEmpty()) {
            throw new ValidationException("Please correct the pricing settings.", errors);
        }
        return new PricingSettings(gstPercent.movePointLeft(2), freeDeliveryAbove, deliveryFee, codMaxAmount,
                maxQtyPerItem.intValue());
    }

    /** Reads a number within [min, max] with at most {@code decimals} decimals; otherwise adds an error. */
    private static BigDecimal number(String text, String field, String label, String min, String max, int decimals,
                                     Map<String, String> errors) {
        if (text != null) {
            try {
                BigDecimal _number = new BigDecimal(text.trim());
                if (_number.compareTo(new BigDecimal(min)) >= 0 && _number.compareTo(new BigDecimal(max)) <= 0
                        && _number.scale() <= decimals) {
                    return _number;
                }
            } catch (NumberFormatException ignored) {
                // reported below
            }
        }
        String range = label + " must be a number from " + min + " to " + max;
        if (decimals == 0) {
            errors.put(field, range + ", without decimals.");
        } else {
            errors.put(field, range + ", with at most " + decimals + " decimals.");
        }
        return null;
    }
}
