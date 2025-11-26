package com.example.sbms.model;

public class BusinessStats {
    private Long id;
    private String businessName;
    private String ownerName;
    private String businessCategory;
    private Double totalSales;

    // Constructors
    public BusinessStats() {}

    public BusinessStats(Long id, String businessName, String ownerName, String businessCategory, Double totalSales) {
        this.id = id;
        this.businessName = businessName;
        this.ownerName = ownerName;
        this.businessCategory = businessCategory;
        this.totalSales = totalSales;
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getBusinessName() {
        return businessName;
    }

    public void setBusinessName(String businessName) {
        this.businessName = businessName;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    public String getBusinessCategory() {
        return businessCategory;
    }

    public void setBusinessCategory(String businessCategory) {
        this.businessCategory = businessCategory;
    }

    public Double getTotalSales() {
        return totalSales;
    }

    public void setTotalSales(Double totalSales) {
        this.totalSales = totalSales;
    }
}