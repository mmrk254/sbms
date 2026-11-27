package com.sbms.repository;

import com.sbms.entity.Expense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    java.util.Optional<Expense> findByIdAndBusinessId(Long id, Long businessId);

    List<Expense> findByBusinessIdOrderByExpenseDateDesc(Long businessId);

    List<Expense> findByBusinessIdAndCategoryOrderByExpenseDateDesc(Long businessId, String category);

    @Query("SELECT e FROM Expense e WHERE e.businessId = :businessId AND " +
            "e.expenseDate BETWEEN :startDate AND :endDate ORDER BY e.expenseDate DESC")
    List<Expense> findByBusinessIdAndDateRange(
            @Param("businessId") Long businessId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM Expense e WHERE e.businessId = :businessId")
    BigDecimal getTotalExpensesByBusiness(@Param("businessId") Long businessId);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM Expense e WHERE e.businessId = :businessId AND " +
            "e.expenseDate BETWEEN :startDate AND :endDate")
    BigDecimal getTotalExpensesByBusinessAndDateRange(
            @Param("businessId") Long businessId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);

    @Query("SELECT DISTINCT e.category FROM Expense e WHERE e.businessId = :businessId ORDER BY e.category")
    List<String> findCategoriesByBusinessId(@Param("businessId") Long businessId);
}
