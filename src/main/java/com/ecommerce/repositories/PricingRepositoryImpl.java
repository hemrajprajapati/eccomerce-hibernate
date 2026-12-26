package com.ecommerce.repositories;

import java.util.Optional;

import com.ecommerce.dao.PricingDaoImpl;
import com.ecommerce.dao.interfaces.PricingDao;
import com.ecommerce.models.product.PricingSettings;
import com.ecommerce.repositories.interfaces.PricingRepository;

/** {@link PricingRepository} backed by {@link PricingDao}, which has the queries. */
public class PricingRepositoryImpl implements PricingRepository {

    private final PricingDao pricingDao = new PricingDaoImpl();

    @Override
    public Optional<PricingSettings> find() {
        return Optional.ofNullable(pricingDao.find());
    }

    @Override
    public PricingSettings save(PricingSettings settings) {
        pricingDao.save(settings);
        return pricingDao.find();
    }
}
