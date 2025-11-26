package com.sbms.service;

import com.sbms.dto.ProductDto;
import com.sbms.dto.ProductRequestDto;
import com.sbms.entity.Product;
import com.sbms.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class ProductService {

    @Autowired
    private ProductRepository productRepository;

    public List<ProductDto> getAllProductsByBusiness(Long businessId) {
        return productRepository.findByBusinessIdOrderByNameAsc(businessId)
                .stream()
                .map(this::convertToDto)
                .collect(Collectors.toList());
    }

    public List<ProductDto> getLowStockProducts(Long businessId) {
        return productRepository.findLowStockProductsByBusinessId(businessId)
                .stream()
                .map(this::convertToDto)
                .collect(Collectors.toList());
    }

    public List<ProductDto> getProductsByCategory(Long businessId, String category) {
        return productRepository.findByBusinessIdAndCategoryOrderByNameAsc(businessId, category)
                .stream()
                .map(this::convertToDto)
                .collect(Collectors.toList());
    }

    public List<String> getCategoriesByBusiness(Long businessId) {
        return productRepository.findCategoriesByBusinessId(businessId);
    }

    public Optional<ProductDto> getProductById(Long id, Long businessId) {
        return productRepository.findById(id)
                .filter(product -> product.getBusinessId().equals(businessId))
                .map(this::convertToDto);
    }

    @Transactional
    public ProductDto createProduct(Long businessId, ProductRequestDto requestDto) {
        Product product = new Product();
        product.setBusinessId(businessId);
        product.setName(requestDto.getName());
        product.setStock(requestDto.getStock());
        product.setLowStockPoint(requestDto.getLowStockPoint());
        product.setPrice(requestDto.getPrice());
        product.setCategory(requestDto.getCategory());
        product.setImagePath(requestDto.getImagePath());
        product.setDescription(requestDto.getDescription());

        Product savedProduct = productRepository.save(product);
        return convertToDto(savedProduct);
    }

    @Transactional
    public Optional<ProductDto> updateProduct(Long id, Long businessId, ProductRequestDto requestDto) {
        return productRepository.findById(id)
                .filter(product -> product.getBusinessId().equals(businessId))
                .map(product -> {
                    product.setName(requestDto.getName());
                    product.setStock(requestDto.getStock());
                    product.setLowStockPoint(requestDto.getLowStockPoint());
                    product.setPrice(requestDto.getPrice());
                    product.setCategory(requestDto.getCategory());
                    product.setImagePath(requestDto.getImagePath());
                    product.setDescription(requestDto.getDescription());

                    Product updatedProduct = productRepository.save(product);
                    return convertToDto(updatedProduct);
                });
    }

    @Transactional
    public boolean deleteProduct(Long id, Long businessId) {
        return productRepository.findById(id)
                .filter(product -> product.getBusinessId().equals(businessId))
                .map(product -> {
                    productRepository.delete(product);
                    return true;
                })
                .orElse(false);
    }

    public long getLowStockCount(Long businessId) {
        return productRepository.countByBusinessIdAndStockLessThanEqual(businessId, 0);
    }

    private ProductDto convertToDto(Product product) {
        ProductDto dto = new ProductDto();
        dto.setId(product.getId());
        dto.setBusinessId(product.getBusinessId());
        dto.setName(product.getName());
        dto.setStock(product.getStock());
        dto.setLowStockPoint(product.getLowStockPoint());
        dto.setPrice(product.getPrice());
        dto.setCategory(product.getCategory());
        dto.setImagePath(product.getImagePath());
        dto.setDescription(product.getDescription());
        dto.setLowStock(product.isLowStock());
        return dto;
    }
}