package com.sbms.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductDto {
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
}