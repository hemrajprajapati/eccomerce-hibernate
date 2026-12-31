package com.ecommerce.repositories;

import java.util.List;
import java.util.Optional;

import com.ecommerce.dao.ProductDao;
import com.ecommerce.dao.interfaces.ProductDaoInterface;
import com.ecommerce.dto.product.ProductResponseDto;
import com.ecommerce.models.product.Product;
import com.ecommerce.repositories.interfaces.ProductRepositoryInterface;

/** {@link ProductRepositoryInterface} backed by {@link ProductDaoInterface}, which has the queries. */
public class ProductRepository implements ProductRepositoryInterface {

    private final ProductDaoInterface productDao = new ProductDao();

    @Override
    public List<ProductResponseDto> findAll() {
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
