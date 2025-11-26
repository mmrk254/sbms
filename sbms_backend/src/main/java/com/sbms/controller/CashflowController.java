package com.sbms.controller;

import com.sbms.repository.SaleRepository;
import com.sbms.service.ExpenseService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/cashflow")
@CrossOrigin(origins = "*")
public class CashflowController {

    @Autowired
    private SaleRepository saleRepository;

    @Autowired
    private ExpenseService expenseService;

    /**
     * Get monthly cashflow for a business (Total Sales - Total Expenses)
     */
    @GetMapping("/business/{businessId}/monthly")
    public ResponseEntity<Map<String, Object>> getMonthlyCashflow(@PathVariable Long businessId) {
        // Get current month's start and end
        LocalDateTime now = LocalDateTime.now();
        YearMonth currentMonth = YearMonth.from(now);
        LocalDateTime startOfMonth = currentMonth.atDay(1).atStartOfDay();
        LocalDateTime endOfMonth = currentMonth.atEndOfMonth().atTime(23, 59, 59);

        return getCashflowForPeriod(businessId, startOfMonth, endOfMonth);
    }

    /**
     * Get cashflow for a specific date range
     */
    @GetMapping("/business/{businessId}/range")
    public ResponseEntity<Map<String, Object>> getCashflowByDateRange(
            @PathVariable Long businessId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        return getCashflowForPeriod(businessId, startDate, endDate);
    }

    /**
     * Get all-time cashflow for a business
     */
    @GetMapping("/business/{businessId}/all-time")
    public ResponseEntity<Map<String, Object>> getAllTimeCashflow(@PathVariable Long businessId) {
        // Use a very old start date to get all records
        LocalDateTime startDate = LocalDateTime.of(2000, 1, 1, 0, 0);
        LocalDateTime endDate = LocalDateTime.now();

        return getCashflowForPeriod(businessId, startDate, endDate);
    }

    /**
     * Helper method to calculate cashflow for a given period
     */
    private ResponseEntity<Map<String, Object>> getCashflowForPeriod(
            Long businessId, LocalDateTime startDate, LocalDateTime endDate) {

        // Convert LocalDateTime to milliseconds for sale query
        long startMillis = startDate.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
        long endMillis = endDate.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();

        // Get total sales
        Double totalSalesDouble = saleRepository.findSalesForBusinessOnDay(businessId, startMillis, endMillis)
                .stream()
                .mapToDouble(sale -> sale.getAmountPaidKes() != null ? sale.getAmountPaidKes() : 0.0)
                .sum();
        BigDecimal totalSales = BigDecimal.valueOf(totalSalesDouble);

        // Get total expenses
        BigDecimal totalExpenses = expenseService.getTotalExpensesByDateRange(businessId, startDate, endDate);

        // Calculate cashflow
        BigDecimal cashflow = totalSales.subtract(totalExpenses);

        Map<String, Object> response = new HashMap<>();
        response.put("businessId", businessId);
        response.put("startDate", startDate);
        response.put("endDate", endDate);
        response.put("totalSales", totalSales);
        response.put("totalExpenses", totalExpenses);
        response.put("cashflow", cashflow);
        response.put("isPositive", cashflow.compareTo(BigDecimal.ZERO) >= 0);

        return ResponseEntity.ok(response);
    }
}