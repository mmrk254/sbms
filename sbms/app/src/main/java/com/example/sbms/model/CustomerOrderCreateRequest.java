package com.example.sbms.model;

import java.util.List;

public class CustomerOrderCreateRequest {
    private Long businessId;
    private String customerName;
    private String customerPhone;
    private String deliveryAddress;
    private String deliveryType; // DELIVERY or PICKUP
    private String paymentMethod; // Mpesa or Cash
    private List<CustomerOrderItemRequest> items;

    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getCustomerPhone() { return customerPhone; }
    public void setCustomerPhone(String customerPhone) { this.customerPhone = customerPhone; }
    public String getDeliveryAddress() { return deliveryAddress; }
    public void setDeliveryAddress(String deliveryAddress) { this.deliveryAddress = deliveryAddress; }
    public String getDeliveryType() { return deliveryType; }
    public void setDeliveryType(String deliveryType) { this.deliveryType = deliveryType; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public List<CustomerOrderItemRequest> getItems() { return items; }
    public void setItems(List<CustomerOrderItemRequest> items) { this.items = items; }
}

