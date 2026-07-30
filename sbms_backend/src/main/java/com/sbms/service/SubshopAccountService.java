package com.sbms.service;

import com.sbms.dto.SubshopAccountLoginRequestDto;
import com.sbms.dto.SubshopAccountLoginResponseDto;
import com.sbms.dto.SubshopAccountRegisterRequestDto;
import com.sbms.dto.SubshopAccountViewDto;
import com.sbms.entity.Employee;
import com.sbms.entity.SubshopAccount;
import com.sbms.model.Business;
import com.sbms.repository.BusinessRepository;
import com.sbms.repository.EmployeeRepository;
import com.sbms.repository.SubshopAccountRepository;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class SubshopAccountService {

    private final SubshopAccountRepository accountRepository;
    private final EmployeeRepository employeeRepository;
    private final BusinessRepository businessRepository;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public SubshopAccountService(SubshopAccountRepository accountRepository,
                                 EmployeeRepository employeeRepository,
                                 BusinessRepository businessRepository) {
        this.accountRepository = accountRepository;
        this.employeeRepository = employeeRepository;
        this.businessRepository = businessRepository;
    }

    @Transactional
    public void register(SubshopAccountRegisterRequestDto request) {
        if (request == null) throw new IllegalArgumentException("request is required");
        if (request.getBusinessId() == null) throw new IllegalArgumentException("businessId is required");
        if (request.getEmployeeId() == null) throw new IllegalArgumentException("employeeId is required");
        if (request.getEmail() == null || request.getEmail().isBlank()) throw new IllegalArgumentException("email is required");
        if (request.getPassword() == null || request.getPassword().length() < 6) throw new IllegalArgumentException("password must be at least 6 chars");

        Employee emp = employeeRepository.findByIdAndBusinessId(request.getEmployeeId(), request.getBusinessId())
                .orElseThrow(() -> new IllegalArgumentException("Employee not found for this business"));

        // Ensure the email matches the selected employee to avoid creating accounts for wrong people.
        String employeeEmail = emp.getEmail();
        if (employeeEmail == null || employeeEmail.isBlank()) {
            // If employee email is empty, allow registering anyway and persist the email via account.
            // (We keep Employee unchanged.)
        } else if (!employeeEmail.equalsIgnoreCase(request.getEmail())) {
            throw new IllegalArgumentException("Email does not match the selected employee");
        }

        String email = request.getEmail().trim().toLowerCase();
        String passwordHash = passwordEncoder.encode(request.getPassword());

        Optional<SubshopAccount> byEmployee = accountRepository.findByBusinessIdAndEmployeeId(request.getBusinessId(), request.getEmployeeId());
        Optional<SubshopAccount> existing = accountRepository.findByBusinessIdAndEmailIgnoreCase(request.getBusinessId(), email);
        if (byEmployee.isPresent() && existing.isPresent() && !byEmployee.get().getId().equals(existing.get().getId())) {
            throw new IllegalArgumentException("This employee already has a subshop account");
        }
        SubshopAccount account = byEmployee.orElseGet(() -> existing.orElseGet(() -> {
            SubshopAccount a = new SubshopAccount();
            a.setBusinessId(request.getBusinessId());
            a.setEmail(email);
            return a;
        }));

        account.setEmployeeId(request.getEmployeeId());
        account.setBusinessId(request.getBusinessId());
        account.setEmail(email);
        account.setPasswordHash(passwordHash);
        account.setShopLocation(request.getShopLocation() == null ? null : request.getShopLocation().trim());
        accountRepository.save(account);
    }

    public SubshopAccountLoginResponseDto login(SubshopAccountLoginRequestDto request) {
        if (request == null) throw new IllegalArgumentException("request is required");
        if (request.getEmail() == null || request.getEmail().isBlank()) throw new IllegalArgumentException("email is required");
        if (request.getPassword() == null || request.getPassword().isBlank()) throw new IllegalArgumentException("password is required");
        Long resolvedBusinessId = resolveBusinessId(request);

        String email = request.getEmail().trim().toLowerCase();
        SubshopAccount account = accountRepository
                .findByBusinessIdAndEmailIgnoreCase(resolvedBusinessId, email)
                .orElseThrow(() -> new IllegalArgumentException("Subshop account not found"));

        if (!passwordEncoder.matches(request.getPassword(), account.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid password");
        }

        Employee emp = employeeRepository.findByIdAndBusinessId(account.getEmployeeId(), resolvedBusinessId)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found"));

        SubshopAccountLoginResponseDto dto = new SubshopAccountLoginResponseDto();
        dto.setBusinessId(resolvedBusinessId);
        dto.setEmployeeId(emp.getId());
        dto.setEmployeeName(emp.getFullName());
        dto.setEmployeeEmail(emp.getEmail());
        dto.setEmployeeStatus(emp.getStatus() != null ? emp.getStatus().name() : null);
        return dto;
    }

    private Long resolveBusinessId(SubshopAccountLoginRequestDto request) {
        boolean hasBusinessLookup = request.getBusinessName() != null && !request.getBusinessName().isBlank()
                && request.getOwnerEmail() != null && !request.getOwnerEmail().isBlank();

        // Prefer explicit business identity from login form to avoid stale saved businessId values.
        if (hasBusinessLookup) {
            Business business = businessRepository
                    .findByBusinessNameIgnoreCaseAndEmailIgnoreCase(
                            request.getBusinessName().trim(),
                            request.getOwnerEmail().trim().toLowerCase()
                    )
                    .orElseThrow(() -> new IllegalArgumentException("Business not found"));
            return business.getId();
        }

        if (request.getBusinessId() != null) {
            return request.getBusinessId();
        }

        throw new IllegalArgumentException("Provide business name + owner email");
    }

    public List<SubshopAccountViewDto> listForBusiness(Long businessId) {
        if (businessId == null) throw new IllegalArgumentException("businessId is required");
        List<SubshopAccount> accounts = accountRepository.findByBusinessIdOrderByCreatedAtDesc(businessId);
        return accounts.stream().map(acc -> {
            SubshopAccountViewDto dto = new SubshopAccountViewDto();
            dto.setId(acc.getId());
            dto.setBusinessId(acc.getBusinessId());
            dto.setEmployeeId(acc.getEmployeeId());
            dto.setShopLocation(acc.getShopLocation());
            if (acc.getEmployeeId() != null) {
                employeeRepository.findByIdAndBusinessId(acc.getEmployeeId(), acc.getBusinessId()).ifPresent(emp -> {
                    dto.setEmployeeName(emp.getFullName());
                    dto.setEmployeeEmail(emp.getEmail());
                    dto.setEmployeeStatus(emp.getStatus() != null ? emp.getStatus().name() : null);
                });
            }
            return dto;
        }).collect(Collectors.toList());
    }

    @Transactional
    public void deleteAccount(Long businessId, Long accountId) {
        if (businessId == null) throw new IllegalArgumentException("businessId is required");
        if (accountId == null) throw new IllegalArgumentException("accountId is required");
        SubshopAccount account = accountRepository.findById(accountId)
                .orElseThrow(() -> new IllegalArgumentException("Subshop account not found"));
        if (!businessId.equals(account.getBusinessId())) {
            throw new IllegalArgumentException("Subshop account does not belong to this business");
        }
        accountRepository.delete(account);
    }
}

