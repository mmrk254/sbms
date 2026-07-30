package com.sbms.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PaymentDto {
    private Long id;
    private Long businessId;
    private String customerName;
    private BigDecimal amount;
    private String paymentMethod;
    private String referenceNumber;
    private Long saleId;
    private LocalDateTime paymentDate;
    private LocalDateTime createdAt;
}