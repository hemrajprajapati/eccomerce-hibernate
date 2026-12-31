package com.ecommerce.dao;

import jakarta.persistence.PersistenceException;

import com.ecommerce.dao.interfaces.PricingDaoInterface;
import com.ecommerce.models.product.PricingSettings;
import com.ecommerce.util.DataAccessException;
import com.ecommerce.util.Transactions;

/** {@link PricingDaoInterface} using Hibernate. */
public class PricingDao implements PricingDaoInterface {

    @Override
    public PricingSettings find() {
        try {
            return Transactions.read(_session -> _session.find(PricingSettings.class, PricingSettings.ID));
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the pricing settings", _exception);
        }
    }

    @Override
    public void save(PricingSettings settings) {
        try {
            Transactions.write(_session -> _session.merge(settings));
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not save the pricing settings", _exception);
        }
    }
}
