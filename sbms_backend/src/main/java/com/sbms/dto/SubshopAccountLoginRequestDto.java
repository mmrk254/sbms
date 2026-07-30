package com.sbms.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class SubshopAccountLoginRequestDto {
    private Long businessId;
    private String businessName;
    private String ownerEmail;
    private String email;
    private String password;
}

