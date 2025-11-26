package com.sbms.service;

import com.sbms.dto.EmployeeDto;
import com.sbms.dto.EmployeeRequestDto;
import com.sbms.entity.Employee;
import com.sbms.repository.EmployeeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class EmployeeService {

    @Autowired
    private EmployeeRepository employeeRepository;

    public List<EmployeeDto> getAllEmployeesByBusiness(Long businessId) {
        return employeeRepository.findByBusinessIdOrderByFullNameAsc(businessId)
                .stream()
                .map(this::convertToDto)
                .collect(Collectors.toList());
    }

    public List<EmployeeDto> getActiveEmployees(Long businessId) {
        return employeeRepository.findByBusinessIdAndStatusOrderByFullNameAsc(businessId, Employee.EmployeeStatus.Active)
                .stream()
                .map(this::convertToDto)
                .collect(Collectors.toList());
    }

    public List<EmployeeDto> searchEmployees(Long businessId, String search) {
        return employeeRepository.searchEmployees(businessId, search)
                .stream()
                .map(this::convertToDto)
                .collect(Collectors.toList());
    }

    public Optional<EmployeeDto> getEmployeeById(Long id, Long businessId) {
        return employeeRepository.findByIdAndBusinessId(id, businessId)
                .map(this::convertToDto);
    }

    @Transactional
    public EmployeeDto createEmployee(Long businessId, EmployeeRequestDto requestDto) {
        Employee employee = new Employee();
        employee.setBusinessId(businessId);
        employee.setFullName(requestDto.getFullName());
        employee.setEmail(requestDto.getEmail());
        employee.setPhone(requestDto.getPhone());
        employee.setPosition(requestDto.getPosition());
        employee.setSalary(requestDto.getSalary());
        employee.setStatus(Employee.EmployeeStatus.valueOf(requestDto.getStatus()));

        Employee savedEmployee = employeeRepository.save(employee);
        return convertToDto(savedEmployee);
    }

    @Transactional
    public Optional<EmployeeDto> updateEmployee(Long id, Long businessId, EmployeeRequestDto requestDto) {
        return employeeRepository.findByIdAndBusinessId(id, businessId)
                .map(employee -> {
                    employee.setFullName(requestDto.getFullName());
                    employee.setEmail(requestDto.getEmail());
                    employee.setPhone(requestDto.getPhone());
                    employee.setPosition(requestDto.getPosition());
                    employee.setSalary(requestDto.getSalary());
                    employee.setStatus(Employee.EmployeeStatus.valueOf(requestDto.getStatus()));

                    Employee updatedEmployee = employeeRepository.save(employee);
                    return convertToDto(updatedEmployee);
                });
    }

    @Transactional
    public boolean deleteEmployee(Long id, Long businessId) {
        return employeeRepository.findByIdAndBusinessId(id, businessId)
                .map(employee -> {
                    employeeRepository.delete(employee);
                    return true;
                })
                .orElse(false);
    }

    public long getActiveEmployeeCount(Long businessId) {
        return employeeRepository.countByBusinessIdAndStatus(businessId, Employee.EmployeeStatus.Active);
    }

    private EmployeeDto convertToDto(Employee employee) {
        EmployeeDto dto = new EmployeeDto();
        dto.setId(employee.getId());
        dto.setBusinessId(employee.getBusinessId());
        dto.setFullName(employee.getFullName());
        dto.setEmail(employee.getEmail());
        dto.setPhone(employee.getPhone());
        dto.setPosition(employee.getPosition());
        dto.setSalary(employee.getSalary());
        dto.setDateHired(employee.getDateHired());
        dto.setStatus(employee.getStatus().name());
        return dto;
    }
}