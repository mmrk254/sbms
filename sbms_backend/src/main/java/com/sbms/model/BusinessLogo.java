package com.sbms.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "business_logo")
@Getter
@Setter
public class BusinessLogo {
    @Id
    @Column(name = "business_id")
    private Long businessId;

    @Column(name = "content_type", nullable = false, length = 40)
    private String contentType;

    @Column(name = "image_data", nullable = false, columnDefinition = "bytea")
    private byte[] imageData;
}
