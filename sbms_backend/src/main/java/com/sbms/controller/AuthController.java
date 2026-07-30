package com.sbms.controller;

import com.sbms.dto.BusinessStatsDto;
import com.sbms.model.Business;
import com.sbms.service.BusinessService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@CrossOrigin(origins = "*", allowCredentials = "false")
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private BusinessService businessService;

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Business business) {
        return ResponseEntity.ok(businessService.register(business));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestParam String email, @RequestParam String password) {
        try {
            Business business = businessService.login(email, password);
            return ResponseEntity.ok(business);
        } catch (Exception e) {
            return ResponseEntity.status(401).body("Login failed: " + e.getMessage());
        }
    }

    /**
     * Get top businesses by sales
     */
    @GetMapping("/top-businesses")
    public ResponseEntity<List<BusinessStatsDto>> getTopBusinesses(@RequestParam(defaultValue = "3") int limit) {
        List<BusinessStatsDto> topBusinesses = businessService.getTopBusinessesBySales(limit);
        return ResponseEntity.ok(topBusinesses);
    }

    /**
     * Get business by ID
     */
    @GetMapping("/business/{id}")
    public ResponseEntity<Business> getBusinessById(@PathVariable Long id) {
        return businessService.getBusinessById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Update business name
     */
    @PutMapping("/business/{id}/name")
    public ResponseEntity<?> updateBusinessName(
            @PathVariable Long id,
            @RequestBody Map<String, String> request) {
        String newName = request.get("businessName");
        if (newName == null || newName.trim().isEmpty()) {
            return ResponseEntity.badRequest().body("Business name cannot be empty");
        }

        return businessService.updateBusinessName(id, newName)
                .map(business -> ResponseEntity.ok(Map.of("message", "Business name updated successfully", "business", business)))
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Update business category
     */
    @PutMapping("/business/{id}/category")
    public ResponseEntity<?> updateBusinessCategory(
            @PathVariable Long id,
            @RequestBody Map<String, String> request) {
        String newCategory = request.get("businessCategory");
        if (newCategory == null || newCategory.trim().isEmpty()) {
            return ResponseEntity.badRequest().body("Business category cannot be empty");
        }

        return businessService.updateBusinessCategory(id, newCategory)
                .map(business -> ResponseEntity.ok(Map.of("message", "Business category updated successfully", "business", business)))
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Update business info (name and/or category)
     */
    @PutMapping("/business/{id}/info")
    public ResponseEntity<?> updateBusinessInfo(
            @PathVariable Long id,
            @RequestBody Map<String, String> request) {
        String newName = request.get("businessName");
        String newCategory = request.get("businessCategory");

        if ((newName == null || newName.trim().isEmpty()) &&
                (newCategory == null || newCategory.trim().isEmpty())) {
            return ResponseEntity.badRequest().body("At least one field must be provided");
        }

        return businessService.updateBusinessInfo(id, newName, newCategory)
                .map(business -> ResponseEntity.ok(Map.of("message", "Business info updated successfully", "business", business)))
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Delete business account
     */
    @DeleteMapping("/business/{id}")
    public ResponseEntity<?> deleteBusinessAccount(@PathVariable Long id) {
        boolean deleted = businessService.deleteBusinessAccount(id);
        if (deleted) {
            return ResponseEntity.ok(Map.of("message", "Business account deleted successfully"));
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/business/{id}/change-password")
    public ResponseEntity<?> changePassword(@PathVariable Long id, @RequestBody Map<String, String> request) {
        String current = request.get("currentPassword");
        String next = request.get("newPassword");
        if (current == null || current.isBlank() || next == null || next.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "currentPassword and newPassword are required"));
        }
        if (next.length() < 6) {
            return ResponseEntity.badRequest().body(Map.of("message", "Password must be at least 6 characters"));
        }
        boolean updated = businessService.changePassword(id, current, next);
        if (!updated) {
            return ResponseEntity.status(401).body(Map.of("message", "Incorrect current password"));
        }
        return ResponseEntity.ok(Map.of("message", "Password updated successfully"));
    }

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("ok");
    }
}