package com.ecommerce.repositories;

import java.util.Optional;

import com.ecommerce.dao.PricingDao;
import com.ecommerce.dao.interfaces.PricingDaoInterface;
import com.ecommerce.models.product.PricingSettings;
import com.ecommerce.repositories.interfaces.PricingRepositoryInterface;

/** {@link PricingRepositoryInterface} backed by {@link PricingDaoInterface}, which has the queries. */
public class PricingRepository implements PricingRepositoryInterface {

    private final PricingDaoInterface pricingDao = new PricingDao();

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
