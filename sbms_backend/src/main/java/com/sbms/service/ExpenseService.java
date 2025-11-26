package com.sbms.service;

import com.sbms.dto.ExpenseDto;
import com.sbms.dto.ExpenseRequestDto;
import com.sbms.entity.Employee;
import com.sbms.entity.Expense;
import com.sbms.repository.EmployeeRepository;
import com.sbms.repository.ExpenseRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class ExpenseService {

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    public List<ExpenseDto> getAllExpensesByBusiness(Long businessId) {
        return expenseRepository.findByBusinessIdOrderByExpenseDateDesc(businessId)
                .stream()
                .map(this::convertToDto)
                .collect(Collectors.toList());
    }

    public List<ExpenseDto> getExpensesByCategory(Long businessId, String category) {
        return expenseRepository.findByBusinessIdAndCategoryOrderByExpenseDateDesc(businessId, category)
                .stream()
                .map(this::convertToDto)
                .collect(Collectors.toList());
    }

    public List<ExpenseDto> getExpensesByDateRange(Long businessId, LocalDateTime startDate, LocalDateTime endDate) {
        return expenseRepository.findByBusinessIdAndDateRange(businessId, startDate, endDate)
                .stream()
                .map(this::convertToDto)
                .collect(Collectors.toList());
    }

    public List<String> getExpenseCategories(Long businessId) {
        return expenseRepository.findCategoriesByBusinessId(businessId);
    }

    public BigDecimal getTotalExpenses(Long businessId) {
        return expenseRepository.getTotalExpensesByBusiness(businessId);
    }

    public BigDecimal getTotalExpensesByDateRange(Long businessId, LocalDateTime startDate, LocalDateTime endDate) {
        return expenseRepository.getTotalExpensesByBusinessAndDateRange(businessId, startDate, endDate);
    }

    /**
     * Get total salary expenses for a business (sum of all active employee salaries)
     */
    public BigDecimal getTotalSalaryExpenses(Long businessId) {
        List<Employee> activeEmployees = employeeRepository.findByBusinessIdAndStatusOrderByFullNameAsc(
                businessId, Employee.EmployeeStatus.Active);

        return activeEmployees.stream()
                .map(Employee::getSalary)
                .filter(salary -> salary != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Optional<ExpenseDto> getExpenseById(Long id) {
        return expenseRepository.findById(id)
                .map(this::convertToDto);
    }

    @Transactional
    public ExpenseDto createExpense(Long businessId, ExpenseRequestDto requestDto) {
        Expense expense = new Expense();
        expense.setBusinessId(businessId);
        expense.setCategory(requestDto.getCategory());
        expense.setDescription(requestDto.getDescription());
        expense.setAmount(requestDto.getAmount());
        expense.setExpenseDate(LocalDateTime.now());

        Expense savedExpense = expenseRepository.save(expense);
        return convertToDto(savedExpense);
    }

    /**
     * Automatically create salary expenses for all active employees
     */
    @Transactional
    public List<ExpenseDto> createSalaryExpensesForEmployees(Long businessId) {
        List<Employee> activeEmployees = employeeRepository.findByBusinessIdAndStatusOrderByFullNameAsc(
                businessId, Employee.EmployeeStatus.Active);

        return activeEmployees.stream()
                .filter(employee -> employee.getSalary() != null && employee.getSalary().compareTo(BigDecimal.ZERO) > 0)
                .map(employee -> {
                    Expense expense = new Expense();
                    expense.setBusinessId(businessId);
                    expense.setCategory("Salary");
                    expense.setDescription("Salary for " + employee.getFullName() + " - " + employee.getPosition());
                    expense.setAmount(employee.getSalary());
                    expense.setExpenseDate(LocalDateTime.now());

                    Expense savedExpense = expenseRepository.save(expense);
                    return convertToDto(savedExpense);
                })
                .collect(Collectors.toList());
    }

    @Transactional
    public Optional<ExpenseDto> updateExpense(Long id, ExpenseRequestDto requestDto) {
        return expenseRepository.findById(id)
                .map(expense -> {
                    expense.setCategory(requestDto.getCategory());
                    expense.setDescription(requestDto.getDescription());
                    expense.setAmount(requestDto.getAmount());

                    Expense updatedExpense = expenseRepository.save(expense);
                    return convertToDto(updatedExpense);
                });
    }

    @Transactional
    public boolean deleteExpense(Long id) {
        return expenseRepository.findById(id)
                .map(expense -> {
                    expenseRepository.delete(expense);
                    return true;
                })
                .orElse(false);
    }

    private ExpenseDto convertToDto(Expense expense) {
        ExpenseDto dto = new ExpenseDto();
        dto.setId(expense.getId());
        dto.setBusinessId(expense.getBusinessId());
        dto.setCategory(expense.getCategory());
        dto.setDescription(expense.getDescription());
        dto.setAmount(expense.getAmount());
        dto.setExpenseDate(expense.getExpenseDate());
        dto.setCreatedAt(expense.getCreatedAt());
        return dto;
    }
}