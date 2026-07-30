package com.sbms.entity;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonBackReference;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Entity
@Table(name = "customer_order_items")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CustomerOrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    @JsonBackReference
    private CustomerOrder order;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "product_name", length = 150)
    private String productName;

    @Column(name = "product_image_path", columnDefinition = "TEXT")
    private String productImagePath;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "unit_price_kes", nullable = false, precision = 13, scale = 2)
    private BigDecimal unitPriceKes;

    @Column(name = "category", nullable = false, length = 100)
    private String category;
}

