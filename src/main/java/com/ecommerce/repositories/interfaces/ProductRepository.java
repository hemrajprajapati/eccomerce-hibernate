package com.ecommerce.repositories.interfaces;

import java.util.List;
import java.util.Optional;

import com.ecommerce.models.product.Product;

/** Stored products. */
public interface ProductRepository {

    List<Product> findAll();

    Optional<Product> findById(long id);

    /** Locks the product until the transaction ends, so its stock can be changed safely. */
    Optional<Product> findByIdForUpdate(long id);

    long count();

    void saveAll(List<Product> products);
}
