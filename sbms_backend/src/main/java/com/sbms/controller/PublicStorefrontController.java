package com.sbms.controller;

import com.sbms.dto.PublicProductDto;
import com.sbms.dto.PublicReviewDto;
import com.sbms.service.CustomerOrderService;
import com.sbms.service.ProductService;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/public")
public class PublicStorefrontController {
    private final ProductService productService;
    private final CustomerOrderService orderService;

    public PublicStorefrontController(ProductService productService, CustomerOrderService orderService) {
        this.productService = productService;
        this.orderService = orderService;
    }

    @GetMapping("/business/{businessId}/products")
    public List<PublicProductDto> products(@PathVariable Long businessId) {
        return productService.getAllProductsByBusiness(businessId).stream()
                .map(PublicProductDto::new).collect(Collectors.toList());
    }

    @GetMapping("/products/{productId}/business/{businessId}")
    public ResponseEntity<PublicProductDto> product(@PathVariable Long productId, @PathVariable Long businessId) {
        return productService.getProductById(productId, businessId)
                .map(PublicProductDto::new)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/business/{businessId}/reviews")
    @Transactional(readOnly = true)
    public List<PublicReviewDto> reviews(@PathVariable Long businessId, @RequestParam Long productId) {
        return orderService.getOrdersForBusiness(businessId).stream()
                .filter(order -> order.isCustomerConfirmedReceived())
                .filter(order -> order.getFeedbackText() != null && !order.getFeedbackText().isBlank())
                .filter(order -> order.getItems() != null && order.getItems().stream()
                        .anyMatch(item -> productId.equals(item.getProductId())))
                .map(order -> new PublicReviewDto(order.getFeedbackText()))
                .collect(Collectors.toList());
    }
}
