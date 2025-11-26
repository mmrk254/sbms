package com.sbms.repository;

import com.sbms.entity.Sale;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface SaleRepository extends JpaRepository<Sale, Long> {

    List<Sale> findByBusinessId(Long businessId);

    @Query("SELECT s FROM Sale s WHERE s.businessId = :businessId AND s.timestampMillis BETWEEN :start AND :end")
    List<Sale> findSalesForBusinessOnDay(Long businessId, Long start, Long end);
}
