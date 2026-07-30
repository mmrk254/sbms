package com.example.sbms.model;

public class CommissionWithdrawal {
    private Long id;
    private Long businessId;
    private Long employeeId;
    private Double amount;
    private Integer yearValue;
    private Integer monthValue;
    private String status;
    private String decisionReason;
    private String reviewedAt;
    private String createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public Double getAmount() { return amount; }
    public void setAmount(Double amount) { this.amount = amount; }
    public Integer getYearValue() { return yearValue; }
    public void setYearValue(Integer yearValue) { this.yearValue = yearValue; }
    public Integer getMonthValue() { return monthValue; }
    public void setMonthValue(Integer monthValue) { this.monthValue = monthValue; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDecisionReason() { return decisionReason; }
    public void setDecisionReason(String decisionReason) { this.decisionReason = decisionReason; }
    public String getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
