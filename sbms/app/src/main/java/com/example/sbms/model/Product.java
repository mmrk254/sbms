package com.example.sbms.model;

import java.math.BigDecimal;

public class Product {
    private Long id;
    private Long businessId;
    private String name;
    private Integer stock;
    private Integer lowStockPoint;
    private BigDecimal price;
    private String category;
    private String imagePath;
    private String description;
    private boolean isLowStock;

    // Constructors
    public Product() {}

    public Product(String name, Integer stock, Integer lowStockPoint,
                   BigDecimal price, String category, String description) {
        this.name = name;
        this.stock = stock;
        this.lowStockPoint = lowStockPoint;
        this.price = price;
        this.category = category;
        this.description = description;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Integer getStock() { return stock; }
    public void setStock(Integer stock) { this.stock = stock; }

    public Integer getLowStockPoint() { return lowStockPoint; }
    public void setLowStockPoint(Integer lowStockPoint) { this.lowStockPoint = lowStockPoint; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public boolean isLowStock() { return isLowStock; }
    public void setLowStock(boolean lowStock) { isLowStock = lowStock; }
}