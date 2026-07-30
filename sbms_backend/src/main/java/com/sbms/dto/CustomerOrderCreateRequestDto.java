package com.sbms.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
public class CustomerOrderCreateRequestDto {
    private Long businessId;
    private String customerName;
    private String customerPhone;
    private String deliveryAddress;
    private String deliveryType; // DELIVER or PICKUP
    private String paymentMethod; // Mpesa or Cash
    private List<CustomerOrderItemRequestDto> items;
}

