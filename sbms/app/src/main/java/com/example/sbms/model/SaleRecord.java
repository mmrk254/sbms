package com.example.sbms.model;

import com.google.gson.annotations.SerializedName;
import com.example.sbms.utils.TimestampParser;

public class SaleRecord {
    @SerializedName("id")
    private Long id;

    @SerializedName("businessId")
    private Long businessId;

    @SerializedName("productId")
    private Long productId;

    @SerializedName("employeeId")
    private Long employeeId;

    @SerializedName("employeeName")
    private String employeeName;

    @SerializedName("customerName")
    private String customerName;

    @SerializedName("quantity")
    private Integer quantity;

    @SerializedName("amountPaidKes")
    private Double amountPaidKes; // ✅ single JSON field

    @SerializedName("category")
    private String category;

    @SerializedName("timestampMillis")
    private Long timestampMillis;

    @SerializedName("createdAt")
    private String createdAt;

    @SerializedName("receiptUriString")
    private String receiptUriString;

    @SerializedName("paymentMethod")
    private String paymentMethod;

    @SerializedName("referenceNumber")
    private String referenceNumber;

    @SerializedName("productName")
    public String productName;
    public transient boolean paid;

    // --- Getters and Setters ---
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

    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }

    public Double getAmountPaidKes() {
        return amountPaidKes != null ? amountPaidKes : 0.0;  // ✅ fixed line
    }
    public void setAmountPaidKes(Double amountPaidKes) {
        this.amountPaidKes = amountPaidKes;
    }

    public void setAmountPaidKes(String amountPaidKes) {
        try {
            this.amountPaidKes = Double.parseDouble(amountPaidKes);
        } catch (Exception e) {
            this.amountPaidKes = 0.0;
        }
    }


    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public Long getTimestampMillis() {
        // Some payloads send seconds while others send milliseconds.
        if (timestampMillis != null) {
            if (timestampMillis > 0 && timestampMillis < 100000000000L) {
                return timestampMillis * 1000L;
            }
            return timestampMillis;
        }
        long parsed = TimestampParser.parseToMillis(createdAt);
        return parsed > 0 ? parsed : null;
    }
    public void setTimestampMillis(Long timestampMillis) { this.timestampMillis = timestampMillis; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    public String getReceiptUriString() { return receiptUriString; }
    public void setReceiptUriString(String receiptUriString) { this.receiptUriString = receiptUriString; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }


}
