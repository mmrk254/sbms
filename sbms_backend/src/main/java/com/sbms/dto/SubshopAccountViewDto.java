package com.sbms.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class SubshopAccountViewDto {
    private Long id;
    private Long businessId;
    private Long employeeId;
    private String employeeName;
    private String employeeEmail;
    private String employeeStatus;
    private String shopLocation;
}
