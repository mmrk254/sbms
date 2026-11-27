package com.sbms.repository;

import com.sbms.entity.Sale;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SaleRepository extends JpaRepository<Sale, Long> {

    /**
     * Find all sales for a specific business
     */
    List<Sale> findByBusinessIdOrderByTimestampMillisDesc(Long businessId);
    List<Sale> findByBusinessIdAndEmployeeIdOrderByTimestampMillisDesc(Long businessId, Long employeeId);
    Optional<Sale> findByIdAndBusinessId(Long id, Long businessId);
    List<Sale> findByBusinessIdAndEmployeeIdAndTimestampMillisBetween(Long businessId, Long employeeId, Long start, Long end);

    /**
     * Find sales for a business within a time range (e.g., today, this week, this month)
     */
    @Query("SELECT s FROM Sale s WHERE s.businessId = :businessId AND s.timestampMillis BETWEEN :start AND :end")
    List<Sale> findSalesForBusinessOnDay(@Param("businessId") Long businessId,
                                         @Param("start") Long start,
                                         @Param("end") Long end);

    @Query("SELECT s FROM Sale s WHERE s.businessId = :businessId AND s.employeeId = :employeeId AND s.timestampMillis BETWEEN :start AND :end")
    List<Sale> findSalesForEmployeeOnDay(@Param("businessId") Long businessId,
                                         @Param("employeeId") Long employeeId,
                                         @Param("start") Long start,
                                         @Param("end") Long end);

    /**
     * Find all sales for a specific product (useful for product analytics)
     */
    List<Sale> findByProductId(Long productId);

    /**
     * Find all sales for a specific business and product
     */
    List<Sale> findByBusinessIdAndProductId(Long businessId, Long productId);

    /**
     * Count total sales for a business
     */
    long countByBusinessId(Long businessId);

    /**
     * Get recent sales (ordered by timestamp descending)
     */
    @Query("SELECT s FROM Sale s WHERE s.businessId = :businessId ORDER BY s.timestampMillis DESC")
    List<Sale> findRecentSalesByBusinessId(@Param("businessId") Long businessId);

    Optional<Sale> findByBusinessIdAndReferenceNumber(Long businessId, String referenceNumber);
}
