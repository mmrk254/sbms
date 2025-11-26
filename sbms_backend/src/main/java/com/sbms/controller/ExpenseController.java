package com.sbms.controller;

import com.sbms.dto.ExpenseDto;
import com.sbms.dto.ExpenseRequestDto;
import com.sbms.service.ExpenseService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/expenses")
@CrossOrigin(origins = "*")
public class ExpenseController {

    @Autowired
    private ExpenseService expenseService;

    /**
     * Get all expenses for a business
     */
    @GetMapping("/business/{businessId}")
    public ResponseEntity<List<ExpenseDto>> getAllExpenses(@PathVariable Long businessId) {
        List<ExpenseDto> expenses = expenseService.getAllExpensesByBusiness(businessId);
        return ResponseEntity.ok(expenses);
    }

    /**
     * Get expenses by category
     */
    @GetMapping("/business/{businessId}/category/{category}")
    public ResponseEntity<List<ExpenseDto>> getExpensesByCategory(
            @PathVariable Long businessId,
            @PathVariable String category) {
        List<ExpenseDto> expenses = expenseService.getExpensesByCategory(businessId, category);
        return ResponseEntity.ok(expenses);
    }

    /**
     * Get expenses by date range
     */
    @GetMapping("/business/{businessId}/range")
    public ResponseEntity<List<ExpenseDto>> getExpensesByDateRange(
            @PathVariable Long businessId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        List<ExpenseDto> expenses = expenseService.getExpensesByDateRange(businessId, startDate, endDate);
        return ResponseEntity.ok(expenses);
    }

    /**
     * Get expense categories for a business
     */
    @GetMapping("/business/{businessId}/categories")
    public ResponseEntity<List<String>> getExpenseCategories(@PathVariable Long businessId) {
        List<String> categories = expenseService.getExpenseCategories(businessId);
        return ResponseEntity.ok(categories);
    }

    /**
     * Get total expenses for a business
     */
    @GetMapping("/business/{businessId}/total")
    public ResponseEntity<Map<String, BigDecimal>> getTotalExpenses(@PathVariable Long businessId) {
        BigDecimal total = expenseService.getTotalExpenses(businessId);
        return ResponseEntity.ok(Map.of("totalExpenses", total));
    }

    /**
     * Get total salary expenses (sum of active employee salaries)
     */
    @GetMapping("/business/{businessId}/salary-total")
    public ResponseEntity<Map<String, BigDecimal>> getTotalSalaryExpenses(@PathVariable Long businessId) {
        BigDecimal total = expenseService.getTotalSalaryExpenses(businessId);
        return ResponseEntity.ok(Map.of("totalSalaryExpenses", total));
    }

    /**
     * Get a specific expense by ID
     */
    @GetMapping("/{id}")
    public ResponseEntity<ExpenseDto> getExpense(@PathVariable Long id) {
        return expenseService.getExpenseById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Create a new expense
     */
    @PostMapping("/business/{businessId}")
    public ResponseEntity<ExpenseDto> createExpense(
            @PathVariable Long businessId,
            @Valid @RequestBody ExpenseRequestDto requestDto) {
        ExpenseDto createdExpense = expenseService.createExpense(businessId, requestDto);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdExpense);
    }

    /**
     * Auto-create salary expenses for all active employees
     */
    @PostMapping("/business/{businessId}/auto-salary")
    public ResponseEntity<List<ExpenseDto>> createSalaryExpenses(@PathVariable Long businessId) {
        List<ExpenseDto> salaryExpenses = expenseService.createSalaryExpensesForEmployees(businessId);
        return ResponseEntity.status(HttpStatus.CREATED).body(salaryExpenses);
    }

    /**
     * Update an existing expense
     */
    @PutMapping("/{id}")
    public ResponseEntity<ExpenseDto> updateExpense(
            @PathVariable Long id,
            @Valid @RequestBody ExpenseRequestDto requestDto) {
        return expenseService.updateExpense(id, requestDto)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Delete an expense
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteExpense(@PathVariable Long id) {
        boolean deleted = expenseService.deleteExpense(id);
        return deleted ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }
}