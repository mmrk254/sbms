package com.sbms.entity;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "customer_orders")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CustomerOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "business_id", nullable = false)
    private Long businessId;

    @Column(name = "customer_name", nullable = false, length = 150)
    private String customerName;

    @Column(name = "customer_phone", length = 30)
    private String customerPhone;

    @Column(name = "delivery_address", columnDefinition = "TEXT")
    private String deliveryAddress;

    /**
     * DELIVER or PICKUP (strings to keep the contract simple for now)
     */
    @Column(name = "delivery_type", nullable = false, length = 20)
    private String deliveryType;

    /**
     * Mpesa or Cash
     */
    @Column(name = "payment_method", nullable = false, length = 20)
    private String paymentMethod;

    /**
     * PENDING, PAID
     */
    @Column(name = "payment_status", nullable = false, length = 20)
    private String paymentStatus = "PENDING";

    @Column(name = "reference_number", length = 120)
    private String referenceNumber;

    /**
     * PLACED, CONFIRMED, DISPATCHED, READY_FOR_PICKUP, COMPLETED
     */
    @Column(name = "order_status", nullable = false, length = 40)
    private String orderStatus = "PLACED";

    @Column(name = "total_amount_kes", nullable = false, precision = 13, scale = 2)
    private BigDecimal totalAmountKes = BigDecimal.ZERO;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JsonManagedReference
    private List<CustomerOrderItem> items = new ArrayList<>();

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "customer_confirmed_received", nullable = false)
    private boolean customerConfirmedReceived = false;

    @Column(name = "feedback_text", columnDefinition = "TEXT")
    private String feedbackText;
}

