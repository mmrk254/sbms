package com.sbms.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class CustomerOrderItemRequestDto {
    private Long productId;
    private Integer quantity;
}

