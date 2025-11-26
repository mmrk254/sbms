package com.example.sbms.model;

import com.google.gson.annotations.SerializedName;

public class SaleRecord {
    @SerializedName("id")
    private Long id;

    @SerializedName("businessId")
    private Long businessId;

    @SerializedName("productId")
    private Long productId;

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

    @SerializedName("receiptUriString")
    private String receiptUriString;

    // For UI display only (not serialized)
    public transient String productName;
    public transient String paymentMethod;
    public transient boolean paid;

    // --- Getters and Setters ---
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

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

    public Long getTimestampMillis() { return timestampMillis; }
    public void setTimestampMillis(Long timestampMillis) { this.timestampMillis = timestampMillis; }

    public String getReceiptUriString() { return receiptUriString; }
    public void setReceiptUriString(String receiptUriString) { this.receiptUriString = receiptUriString; }
}
