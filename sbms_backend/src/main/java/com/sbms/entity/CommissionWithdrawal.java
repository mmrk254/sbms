package com.sbms.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "commission_withdrawals")
public class CommissionWithdrawal {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "business_id", nullable = false)
    private Long businessId;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(nullable = false)
    private Double amount;

    @Column(nullable = false)
    private Integer yearValue;

    @Column(nullable = false)
    private Integer monthValue;

    @Column(nullable = false)
    private String status = "PENDING";

    @Column(name = "decision_reason", length = 500)
    private String decisionReason;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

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
    public Instant getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(Instant reviewedAt) { this.reviewedAt = reviewedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
