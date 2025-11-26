package com.sbms.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ExpenseDto {
    private Long id;
    private Long businessId;
    private String category;
    private String description;
    private BigDecimal amount;
    private LocalDateTime expenseDate;
    private LocalDateTime createdAt;
}