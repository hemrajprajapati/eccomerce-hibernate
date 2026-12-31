package com.ecommerce.dao.interfaces;

import java.util.List;

import com.ecommerce.dto.product.ProductResponseDto;
import com.ecommerce.models.product.Product;

/** Queries on the products table. */
public interface ProductDaoInterface {

    List<ProductResponseDto> findAll();

    /** The entity, for linking a cart line to it. Null if there is no such product. */
    Product findById(long id);

    /** Locks the row and re-reads it; the lock lasts until the transaction ends. Null if there is no such product. */
    Product findByIdForUpdate(long id);

    long count();

    void saveAll(List<Product> products);
}
