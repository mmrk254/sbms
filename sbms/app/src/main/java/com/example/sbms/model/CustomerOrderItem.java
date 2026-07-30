package com.example.sbms.model;

import java.math.BigDecimal;

public class CustomerOrderItem {
    private Long id;
    private Long productId;
    private String productName;
    private String productImagePath;
    private Integer quantity;
    private Double unitPriceKes;
    private String category;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getProductImagePath() { return productImagePath; }
    public void setProductImagePath(String productImagePath) { this.productImagePath = productImagePath; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public Double getUnitPriceKes() { return unitPriceKes; }
    public void setUnitPriceKes(Double unitPriceKes) { this.unitPriceKes = unitPriceKes; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
}

