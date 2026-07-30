package com.sbms.service;

import com.sbms.dto.BusinessStatsDto;
import com.sbms.model.Business;
import com.sbms.repository.BusinessRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class BusinessService {

    @Autowired
    private BusinessRepository businessRepository;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public Business register(Business business) {
        business.setEmail(normalizeEmail(business.getEmail()));
        business.setPasswordHash(passwordEncoder.encode(business.getPasswordHash()));
        return businessRepository.save(business);
    }

    public Business login(String email, String password) {
        String normalizedEmail = normalizeEmail(email);
        Business business = businessRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new RuntimeException("Business not found"));

        String storedPassword = business.getPasswordHash();
        boolean passwordMatches = passwordEncoder.matches(password, storedPassword);
        boolean legacyPlainTextMatch = storedPassword != null && storedPassword.equals(password);

        if (!passwordMatches && !legacyPlainTextMatch) {
            throw new RuntimeException("Invalid password");
        }

        if (legacyPlainTextMatch && storedPassword != null && !storedPassword.startsWith("$2")) {
            business.setPasswordHash(passwordEncoder.encode(password));
            businessRepository.save(business);
        }

        return business;
    }

    /**
     * Get top businesses by total sales
     */
    public List<BusinessStatsDto> getTopBusinessesBySales(int limit) {
        List<Object[]> results = businessRepository.findTopBusinessesBySales(limit);

        return results.stream()
                .map(row -> {
                    BusinessStatsDto dto = new BusinessStatsDto();
                    dto.setId(((Number) row[0]).longValue());
                    dto.setBusinessName((String) row[1]);
                    dto.setOwnerName((String) row[2]);
                    dto.setBusinessCategory((String) row[3]);

                    // Handle different number types from database
                    Number salesNumber = (Number) row[4];
                    dto.setTotalSales(salesNumber != null ?
                            new BigDecimal(salesNumber.toString()) : BigDecimal.ZERO);

                    return dto;
                })
                .collect(Collectors.toList());
    }

    /**
     * Get business by ID
     */
    public Optional<Business> getBusinessById(Long id) {
        return businessRepository.findById(id);
    }

    /**
     * Update business name
     */
    @Transactional
    public Optional<Business> updateBusinessName(Long businessId, String newBusinessName) {
        return businessRepository.findById(businessId)
                .map(business -> {
                    business.setBusinessName(newBusinessName);
                    return businessRepository.save(business);
                });
    }

    /**
     * Update business category
     */
    @Transactional
    public Optional<Business> updateBusinessCategory(Long businessId, String newCategory) {
        return businessRepository.findById(businessId)
                .map(business -> {
                    business.setBusinessCategory(newCategory);
                    return businessRepository.save(business);
                });
    }

    /**
     * Update both business name and category
     */
    @Transactional
    public Optional<Business> updateBusinessInfo(Long businessId, String newBusinessName, String newCategory) {
        return businessRepository.findById(businessId)
                .map(business -> {
                    if (newBusinessName != null && !newBusinessName.trim().isEmpty()) {
                        business.setBusinessName(newBusinessName);
                    }
                    if (newCategory != null && !newCategory.trim().isEmpty()) {
                        business.setBusinessCategory(newCategory);
                    }
                    return businessRepository.save(business);
                });
    }

    /**
     * Delete business account
     */
    @Transactional
    public boolean deleteBusinessAccount(Long businessId) {
        return businessRepository.findById(businessId)
                .map(business -> {
                    businessRepository.delete(business);
                    return true;
                })
                .orElse(false);
    }

    @Transactional
    public boolean changePassword(Long businessId, String currentPassword, String newPassword) {
        return businessRepository.findById(businessId).map(business -> {
            String storedPassword = business.getPasswordHash();
            boolean passwordMatches = passwordEncoder.matches(currentPassword, storedPassword);
            boolean legacyPlainTextMatch = storedPassword != null && storedPassword.equals(currentPassword);
            if (!passwordMatches && !legacyPlainTextMatch) {
                return false;
            }
            business.setPasswordHash(passwordEncoder.encode(newPassword));
            businessRepository.save(business);
            return true;
        }).orElse(false);
    }

    private String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase();
    }
}
