package com.sbms.repository;

import com.sbms.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findByBusinessIdOrderByNameAsc(Long businessId);

    @Query("SELECT p FROM Product p WHERE p.businessId = :businessId AND p.stock <= p.lowStockPoint ORDER BY p.stock ASC")
    List<Product> findLowStockProductsByBusinessId(@Param("businessId") Long businessId);

    List<Product> findByBusinessIdAndCategoryOrderByNameAsc(Long businessId, String category);

    @Query("SELECT DISTINCT p.category FROM Product p WHERE p.businessId = :businessId")
    List<String> findCategoriesByBusinessId(@Param("businessId") Long businessId);

    long countByBusinessIdAndStockLessThanEqual(Long businessId, Integer stock);
}