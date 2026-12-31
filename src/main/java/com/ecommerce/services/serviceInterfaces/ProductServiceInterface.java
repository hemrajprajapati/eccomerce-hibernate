package com.ecommerce.services.serviceInterfaces;

import java.util.List;

import com.ecommerce.dto.product.ProductRequestDto;
import com.ecommerce.dto.product.ProductResponseDto;

/** The product catalogue. */
public interface ProductServiceInterface {

    List<ProductResponseDto> findAll();

    long count();

    /** Adds the products only if the catalogue is empty. Returns true if they were added. */
    boolean seedIfEmpty(List<ProductRequestDto> products);
}
