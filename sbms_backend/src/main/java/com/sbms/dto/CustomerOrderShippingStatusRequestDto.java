package com.sbms.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class CustomerOrderShippingStatusRequestDto {
    /**
     * For delivery type: DISPATCHED
     * For pickup type: READY_FOR_PICKUP
     */
    private String shippingStatus;
}

