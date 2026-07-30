package com.sbms.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class SubshopAccountRegisterRequestDto {
    private Long businessId;
    private Long employeeId;
    private String email;
    private String password;
    private String shopLocation;
}

