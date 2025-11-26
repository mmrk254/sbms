package com.sbms.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BusinessStatsDto {
    private Long id;
    private String businessName;
    private String ownerName;
    private String businessCategory;
    private BigDecimal totalSales;
}