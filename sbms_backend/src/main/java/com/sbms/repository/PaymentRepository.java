package com.sbms.repository;

import com.sbms.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByIdAndBusinessId(Long id, Long businessId);

    List<Payment> findByBusinessIdOrderByPaymentDateDesc(Long businessId);

    @Query("SELECT p FROM Payment p WHERE p.businessId = :businessId AND " +
            "p.paymentDate BETWEEN :startDate AND :endDate ORDER BY p.paymentDate DESC")
    List<Payment> findByBusinessIdAndDateRange(
            @Param("businessId") Long businessId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.businessId = :businessId")
    Double getTotalPaymentsByBusiness(@Param("businessId") Long businessId);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.businessId = :businessId AND " +
            "p.paymentDate BETWEEN :startDate AND :endDate")
    Double getTotalPaymentsByBusinessAndDateRange(
            @Param("businessId") Long businessId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);

    Optional<Payment> findByBusinessIdAndReferenceNumber(Long businessId, String referenceNumber);
}
