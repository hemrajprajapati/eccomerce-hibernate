package com.ecommerce.dao;

import java.util.List;

import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceException;
import org.hibernate.Session;

import com.ecommerce.dao.interfaces.ProductDaoInterface;
import com.ecommerce.dto.product.ProductResponseDto;
import com.ecommerce.models.product.Product;
import com.ecommerce.util.DataAccessException;
import com.ecommerce.util.Transactions;

/** {@link ProductDaoInterface} using Hibernate. */
public class ProductDao implements ProductDaoInterface {

    @Override
    public List<ProductResponseDto> findAll() {
        try {
            return Transactions.read(_session -> _session.createQuery("FROM Product p ORDER BY p.id", Product.class)
                    .list().stream().map(ProductResponseDto::fromEntity).toList());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load the products", _exception);
        }
    }

    @Override
    public Product findById(long id) {
        try {
            return Transactions.read(_session -> _session.get(Product.class, id));
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not load product " + id, _exception);
        }
    }

    @Override
    public Product findByIdForUpdate(long id) {
        try {
            Session _session = Transactions.required();
            Product _product = _session.find(Product.class, id);
            // Always re-read the row: if the product was already loaded (with the cart, say), a locking find()
            // would return the stock from before the lock, and two checkouts could sell the same last unit.
            if (_product != null) {
                _session.refresh(_product, LockModeType.PESSIMISTIC_WRITE);
            }
            return _product;
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not lock product " + id, _exception);
        }
    }

    @Override
    public long count() {
        try {
            return Transactions.read(_session -> _session.createQuery("SELECT count(p) FROM Product p", Long.class).getSingleResult());
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not count the products", _exception);
        }
    }

    @Override
    public void saveAll(List<Product> products) {
        try {
            Transactions.write(_session -> {
                products.forEach(_session::persist);
                return null;
            });
        } catch (PersistenceException _exception) {
            throw new DataAccessException("Could not save the products", _exception);
        }
    }
}
