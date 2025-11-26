package com.sbms.controller;

import com.sbms.dto.ProductDto;
import com.sbms.dto.ProductRequestDto;
import com.sbms.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
@CrossOrigin(origins = "*")
public class ProductController {

    @Autowired
    private ProductService productService;

    @GetMapping("/business/{businessId}")
    public ResponseEntity<List<ProductDto>> getAllProducts(@PathVariable Long businessId) {
        List<ProductDto> products = productService.getAllProductsByBusiness(businessId);
        return ResponseEntity.ok(products);
    }

    @GetMapping("/business/{businessId}/low-stock")
    public ResponseEntity<List<ProductDto>> getLowStockProducts(@PathVariable Long businessId) {
        List<ProductDto> products = productService.getLowStockProducts(businessId);
        return ResponseEntity.ok(products);
    }

    @GetMapping("/business/{businessId}/categories")
    public ResponseEntity<List<String>> getCategories(@PathVariable Long businessId) {
        List<String> categories = productService.getCategoriesByBusiness(businessId);
        return ResponseEntity.ok(categories);
    }

    @GetMapping("/business/{businessId}/category/{category}")
    public ResponseEntity<List<ProductDto>> getProductsByCategory(
            @PathVariable Long businessId,
            @PathVariable String category) {
        List<ProductDto> products = productService.getProductsByCategory(businessId, category);
        return ResponseEntity.ok(products);
    }

    @GetMapping("/{id}/business/{businessId}")
    public ResponseEntity<ProductDto> getProduct(@PathVariable Long id, @PathVariable Long businessId) {
        return productService.getProductById(id, businessId)
                .map(product -> ResponseEntity.ok(product))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/business/{businessId}")
    public ResponseEntity<ProductDto> createProduct(
            @PathVariable Long businessId,
            @Valid @RequestBody ProductRequestDto requestDto) {
        ProductDto createdProduct = productService.createProduct(businessId, requestDto);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdProduct);
    }

    @PutMapping("/{id}/business/{businessId}")
    public ResponseEntity<ProductDto> updateProduct(
            @PathVariable Long id,
            @PathVariable Long businessId,
            @Valid @RequestBody ProductRequestDto requestDto) {
        return productService.updateProduct(id, businessId, requestDto)
                .map(product -> ResponseEntity.ok(product))
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}/business/{businessId}")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long id, @PathVariable Long businessId) {
        boolean deleted = productService.deleteProduct(id, businessId);
        return deleted ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }

    @GetMapping("/business/{businessId}/low-stock-count")
    public ResponseEntity<Long> getLowStockCount(@PathVariable Long businessId) {
        long count = productService.getLowStockCount(businessId);
        return ResponseEntity.ok(count);
    }
}