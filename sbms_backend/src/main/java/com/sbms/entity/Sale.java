package com.sbms.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "sale")
public class Sale {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "business_id", nullable = false)
    private Long businessId;

    @Column(name = "product_id")
    private Long productId;

    @Column(name = "employee_id")
    private Long employeeId;

    @Column(name = "customer_name")
    private String customerName;

    @Column(name = "payment_method")
    private String paymentMethod;

    @Column(name = "reference_number")
    private String referenceNumber;

    @Column(nullable = false)
    private Integer quantity;

    @Column(name = "amount_paid_kes", nullable = false)
    private Double amountPaidKes;

    private String category;

    @Column(name = "timestamp_millis", nullable = false)
    private Long timestampMillis;

    @Column(name = "receipt_uri_string", columnDefinition = "TEXT")
    private String receiptUriString;

    @Column(name = "created_at", updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at")
    private Instant updatedAt = Instant.now();

    // Getters & Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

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

    public Long getTimestampMillis() { return timestampMillis; }
    public void setTimestampMillis(Long timestampMillis) { this.timestampMillis = timestampMillis; }

    public String getReceiptUriString() { return receiptUriString; }
    public void setReceiptUriString(String receiptUriString) { this.receiptUriString = receiptUriString; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
