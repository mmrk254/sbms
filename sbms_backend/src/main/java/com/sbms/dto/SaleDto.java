package com.sbms.dto;

import java.time.Instant;

public class SaleDto {

    private Long id;
    private Long businessId;
    private Long productId;
    private Long employeeId;
    private String employeeName;
    private String customerName;
    private String paymentMethod;
    private String referenceNumber;
    private Integer quantity;
    private Double amountPaidKes;
    private String category;
    private Long timestampMillis;
    private String receiptUriString;
    private Instant createdAt;
    private Instant updatedAt;

    // Getters & Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }

    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }

    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }

    public Double getAmountPaidKes() { return amountPaidKes; }
    public void setAmountPaidKes(Double amountPaidKes) { this.amountPaidKes = amountPaidKes; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public Long getTimestampMillis() { return timestampMillis; }
    public void setTimestampMillis(Long timestampMillis) { this.timestampMillis = timestampMillis; }

    public String getReceiptUriString() { return receiptUriString; }
    public void setReceiptUriString(String receiptUriString) { this.receiptUriString = receiptUriString; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
