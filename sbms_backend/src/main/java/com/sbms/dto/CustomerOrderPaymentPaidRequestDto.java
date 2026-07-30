package com.sbms.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class CustomerOrderPaymentPaidRequestDto {
    private String referenceNumber; // mpesa receipt/transaction code
}

