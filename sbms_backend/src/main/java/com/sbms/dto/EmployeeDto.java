package com.sbms.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EmployeeDto {
    private Long id;
    private Long businessId;
    private String fullName;
    private String email;
    private String phone;
    private String position;
    private BigDecimal salary;
    private LocalDateTime dateHired;
    private String status;
}