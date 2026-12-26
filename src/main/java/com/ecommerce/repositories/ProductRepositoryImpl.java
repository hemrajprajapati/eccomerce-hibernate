package com.ecommerce.repositories;

import java.util.List;
import java.util.Optional;

import com.ecommerce.dao.ProductDaoImpl;
import com.ecommerce.dao.interfaces.ProductDao;
import com.ecommerce.models.product.Product;
import com.ecommerce.repositories.interfaces.ProductRepository;

/** {@link ProductRepository} backed by {@link ProductDao}, which has the queries. */
public class ProductRepositoryImpl implements ProductRepository {

    private final ProductDao productDao = new ProductDaoImpl();

    @Override
    public List<Product> findAll() {
        return productDao.findAll();
    }

    @Override
    public Optional<Product> findById(long id) {
        return Optional.ofNullable(productDao.findById(id));
    }

    @Override
    public Optional<Product> findByIdForUpdate(long id) {
        return Optional.ofNullable(productDao.findByIdForUpdate(id));
    }

    @Override
    public long count() {
        return productDao.count();
    }

    @Override
    public void saveAll(List<Product> products) {
        productDao.saveAll(products);
    }
}
