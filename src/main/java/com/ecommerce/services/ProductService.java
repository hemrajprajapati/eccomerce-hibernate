package com.ecommerce.services;

import java.util.List;

import com.ecommerce.dto.product.ProductRequestDto;
import com.ecommerce.dto.product.ProductResponseDto;
import com.ecommerce.models.product.Product;
import com.ecommerce.repositories.ProductRepository;
import com.ecommerce.repositories.interfaces.ProductRepositoryInterface;
import com.ecommerce.services.serviceInterfaces.ProductServiceInterface;

/** {@link ProductServiceInterface} using the repositories. */
public class ProductService implements ProductServiceInterface {

    private final ProductRepositoryInterface productRepository;

    public ProductService() {
        this(new ProductRepository());
    }

    public ProductService(ProductRepositoryInterface productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    public List<ProductResponseDto> findAll() {
        return productRepository.findAll();
    }

    @Override
    public long count() {
        return productRepository.count();
    }

    @Override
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
