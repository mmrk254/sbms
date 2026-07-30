package com.sbms.dto;

public class SaleRequestDto {

    private Long businessId;
    private Long productId;
    private Long employeeId;
    private String customerName;
    private String paymentMethod;
    private String referenceNumber;
    private Integer quantity;
    private Double amountPaidKes;
    private String category;
    private String receiptUriString;

    // Getters & Setters
    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }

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

    public String getReceiptUriString() { return receiptUriString; }
    public void setReceiptUriString(String receiptUriString) { this.receiptUriString = receiptUriString; }
}
