package com.sbms.repository;

import com.sbms.model.Business;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BusinessRepository extends JpaRepository<Business, Long> {

    Optional<Business> findByEmail(String email);
    Optional<Business> findByEmailIgnoreCase(String email);
    Optional<Business> findByBusinessNameIgnoreCaseAndEmailIgnoreCase(String businessName, String email);

    @Query(value = "SELECT b.id, b.business_name, b.owner_name, b.business_category, " +
            "COALESCE(SUM(s.amount_paid_kes), 0) as total_sales " +
            "FROM business b " +
            "LEFT JOIN sale s ON b.id = s.business_id " +
            "GROUP BY b.id, b.business_name, b.owner_name, b.business_category " +
            "ORDER BY total_sales DESC " +
            "LIMIT :limit",
            nativeQuery = true)
    List<Object[]> findTopBusinessesBySales(@Param("limit") int limit);
}
