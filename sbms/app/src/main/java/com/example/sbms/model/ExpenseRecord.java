package com.example.sbms.model;

public class ExpenseRecord {
    public long id;
    public long businessId;
    public String description;
    public String amountKes;
    public String category;
    public long timestampMillis;

    // Constructor
    public ExpenseRecord() {
    }

    public ExpenseRecord(long businessId, String description, String amountKes,
                         String category, long timestampMillis) {
        this.businessId = businessId;
        this.description = description;
        this.amountKes = amountKes;
        this.category = category;
        this.timestampMillis = timestampMillis;
    }

    // Getters and Setters
    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getBusinessId() {
        return businessId;
    }

    public void setBusinessId(long businessId) {
        this.businessId = businessId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getAmountKes() {
        return amountKes;
    }

    public void setAmountKes(String amountKes) {
        this.amountKes = amountKes;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public long getTimestampMillis() {
        return timestampMillis;
    }

    public void setTimestampMillis(long timestampMillis) {
        this.timestampMillis = timestampMillis;
    }
}