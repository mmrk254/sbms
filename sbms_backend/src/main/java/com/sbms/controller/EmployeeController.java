package com.sbms.controller;

import com.sbms.dto.EmployeeDto;
import com.sbms.dto.EmployeeRequestDto;
import com.sbms.service.EmployeeService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/employees")
@CrossOrigin(origins = "*")
public class EmployeeController {

    @Autowired
    private EmployeeService employeeService;

    @GetMapping("/business/{businessId}")
    public ResponseEntity<List<EmployeeDto>> getAllEmployees(@PathVariable Long businessId) {
        List<EmployeeDto> employees = employeeService.getAllEmployeesByBusiness(businessId);
        return ResponseEntity.ok(employees);
    }

    @GetMapping("/business/{businessId}/active")
    public ResponseEntity<List<EmployeeDto>> getActiveEmployees(@PathVariable Long businessId) {
        List<EmployeeDto> employees = employeeService.getActiveEmployees(businessId);
        return ResponseEntity.ok(employees);
    }

    @GetMapping("/business/{businessId}/search")
    public ResponseEntity<List<EmployeeDto>> searchEmployees(
            @PathVariable Long businessId,
            @RequestParam String query) {
        List<EmployeeDto> employees = employeeService.searchEmployees(businessId, query);
        return ResponseEntity.ok(employees);
    }

    @GetMapping("/{id}/business/{businessId}")
    public ResponseEntity<EmployeeDto> getEmployee(
            @PathVariable Long id,
            @PathVariable Long businessId) {
        return employeeService.getEmployeeById(id, businessId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/business/{businessId}")
    public ResponseEntity<EmployeeDto> createEmployee(
            @PathVariable Long businessId,
            @Valid @RequestBody EmployeeRequestDto requestDto) {
        EmployeeDto createdEmployee = employeeService.createEmployee(businessId, requestDto);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdEmployee);
    }

    @PutMapping("/{id}/business/{businessId}")
    public ResponseEntity<EmployeeDto> updateEmployee(
            @PathVariable Long id,
            @PathVariable Long businessId,
            @Valid @RequestBody EmployeeRequestDto requestDto) {
        return employeeService.updateEmployee(id, businessId, requestDto)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}/business/{businessId}")
    public ResponseEntity<Void> deleteEmployee(
            @PathVariable Long id,
            @PathVariable Long businessId) {
        boolean deleted = employeeService.deleteEmployee(id, businessId);
        return deleted ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }

    @GetMapping("/business/{businessId}/active-count")
    public ResponseEntity<Long> getActiveEmployeeCount(@PathVariable Long businessId) {
        long count = employeeService.getActiveEmployeeCount(businessId);
        return ResponseEntity.ok(count);
    }
}