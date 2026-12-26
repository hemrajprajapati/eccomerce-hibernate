package com.ecommerce.services;

import java.util.List;

import com.ecommerce.dto.product.ProductRequestDto;
import com.ecommerce.dto.product.ProductResponseDto;
import com.ecommerce.models.product.Product;
import com.ecommerce.repositories.ProductRepositoryImpl;
import com.ecommerce.repositories.interfaces.ProductRepository;

/** The product catalogue. */
public class ProductService {

    private final ProductRepository productRepository = new ProductRepositoryImpl();

    public List<ProductResponseDto> findAll() {
        return productRepository.findAll().stream().map(ProductResponseDto::fromEntity).toList();
    }

    public long count() {
        return productRepository.count();
    }

    /** Adds the products only if the catalogue is empty. Returns true if they were added. */
    public boolean seedIfEmpty(List<ProductRequestDto> products) {
        if (productRepository.count() > 0) {
            return false;
        }
        productRepository.saveAll(products.stream().map(ProductService::toEntity).toList());
        return true;
    }

    private static Product toEntity(ProductRequestDto _productRequestDto) {
        return new Product(_productRequestDto.name(), _productRequestDto.description(), _productRequestDto.price(),
                _productRequestDto.imageUrl(), _productRequestDto.stockQuantity());
    }
}
