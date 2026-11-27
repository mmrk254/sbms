package com.sbms.dto;

import java.math.BigDecimal;

public class PublicProductDto {
    private final Long id;
    private final Long businessId;
    private final String name;
    private final Integer stock;
    private final BigDecimal price;
    private final String category;
    private final String imagePath;
    private final String description;

    public PublicProductDto(ProductDto product) {
        this.id = product.getId();
        this.businessId = product.getBusinessId();
        this.name = product.getName();
        this.stock = product.getStock();
        this.price = product.getPrice();
        this.category = product.getCategory();
        this.imagePath = product.getImagePath();
        this.description = product.getDescription();
    }

    public Long getId() { return id; }
    public Long getBusinessId() { return businessId; }
    public String getName() { return name; }
    public Integer getStock() { return stock; }
    public BigDecimal getPrice() { return price; }
    public String getCategory() { return category; }
    public String getImagePath() { return imagePath; }
    public String getDescription() { return description; }
}
