package com.example.sbms.model;

import com.google.gson.annotations.SerializedName;
import com.example.sbms.utils.TimestampParser;

public class Sale {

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
    private Double amountPaidKes;

    @SerializedName("category")
    private String category;

    @SerializedName("receiptUriString")
    private String receiptUriString;

    @SerializedName("timestampMillis")
    private Long timestampMillis;

    @SerializedName("createdAt")
    private String createdAt;

    @SerializedName("updatedAt")
    private String updatedAt;

    // Constructors
    public Sale() {
    }

    public Sale(Long businessId, Long productId, String customerName, Integer quantity,
                Double amountPaidKes, String category) {
        this.businessId = businessId;
        this.productId = productId;
        this.customerName = customerName;
        this.quantity = quantity;
        this.amountPaidKes = amountPaidKes;
        this.category = category;
        this.timestampMillis = System.currentTimeMillis();
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getBusinessId() {
        return businessId;
    }

    public void setBusinessId(Long businessId) {
        this.businessId = businessId;
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public Double getAmountPaidKes() {
        return amountPaidKes;
    }

    public void setAmountPaidKes(Double amountPaidKes) {
        this.amountPaidKes = amountPaidKes;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getReceiptUriString() {
        return receiptUriString;
    }

    public void setReceiptUriString(String receiptUriString) {
        this.receiptUriString = receiptUriString;
    }

    public Long getTimestampMillis() {
        if (timestampMillis != null) {
            if (timestampMillis > 0 && timestampMillis < 100000000000L) {
                return timestampMillis * 1000L;
            }
            return timestampMillis;
        }
        long parsed = TimestampParser.parseToMillis(createdAt);
        return parsed > 0 ? parsed : null;
    }

    public void setTimestampMillis(Long timestampMillis) {
        this.timestampMillis = timestampMillis;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(String updatedAt) {
        this.updatedAt = updatedAt;
    }
}