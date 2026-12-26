package com.ecommerce.dao.interfaces;

import java.util.List;

import com.ecommerce.models.product.Product;

/** Queries on the products table. */
public interface ProductDao {

    List<Product> findAll();

    /** Null if there is no such product. */
    Product findById(long id);

    /** Locks the row and re-reads it; the lock lasts until the transaction ends. Null if there is no such product. */
    Product findByIdForUpdate(long id);

    long count();

    void saveAll(List<Product> products);
}
