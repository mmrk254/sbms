package com.sbms.controller;

import com.sbms.dto.GoogleLoginRequest;
import com.sbms.dto.GoogleBusinessRegistrationRequest;
import com.sbms.model.Business;
import com.sbms.model.BusinessLogo;
import com.sbms.repository.BusinessLogoRepository;
import com.sbms.service.BusinessService;
import com.sbms.service.JwtTokenService;
import com.sbms.service.GoogleSignInService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Base64;

@RestController
@CrossOrigin(origins = "*", allowCredentials = "false")
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final BusinessService businessService;
    private final JwtTokenService jwtTokenService;
    private final GoogleSignInService googleSignInService;
    private final BusinessLogoRepository businessLogoRepository;

    public AuthController(BusinessService businessService, JwtTokenService jwtTokenService,
                          GoogleSignInService googleSignInService,
                          BusinessLogoRepository businessLogoRepository) {
        this.businessService = businessService;
        this.jwtTokenService = jwtTokenService;
        this.googleSignInService = googleSignInService;
        this.businessLogoRepository = businessLogoRepository;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Business business) {
        Business registered = businessService.register(business);
        registered.setAccessToken(jwtTokenService.issueBusinessToken(registered.getId()));
        return ResponseEntity.status(201).body(registered);
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestParam String email, @RequestParam String password) {
        try {
            Business business = businessService.login(email, password);
            business.setAccessToken(jwtTokenService.issueBusinessToken(business.getId()));
            return ResponseEntity.ok(business);
        } catch (Exception e) {
            return ResponseEntity.status(401).body(Map.of("message", "Invalid email or password"));
        }
    }

    @PostMapping("/google")
    public ResponseEntity<?> googleLogin(@RequestBody GoogleLoginRequest request) {
        try {
            Business business = googleSignInService.login(request.getIdToken()).orElse(null);
            if (business == null) {
                return ResponseEntity.status(404).body(Map.of("message", "Complete business registration"));
            }
            business.setAccessToken(jwtTokenService.issueBusinessToken(business.getId()));
            return ResponseEntity.ok(business);
        } catch (IllegalStateException e) {
            log.error("Google sign-in is not configured: {}", e.getMessage());
            return ResponseEntity.status(503).body(Map.of("message", "Google sign-in is not configured"));
        } catch (JwtValidationException e) {
            String reasons = e.getErrors().stream()
                    .map(error -> error.getDescription() == null ? error.getErrorCode() : error.getDescription())
                    .distinct()
                    .reduce((left, right) -> left + "; " + right)
                    .orElse("Google ID token validation failed");
            log.warn("Google ID token validation failed: {}", reasons);
            return ResponseEntity.status(401).body(Map.of("message", "Google sign-in failed"));
        } catch (JwtException e) {
            log.warn("Google ID token could not be decoded ({})", e.getClass().getSimpleName());
            return ResponseEntity.status(401).body(Map.of("message", "Google sign-in failed"));
        } catch (IllegalArgumentException e) {
            log.warn("Google ID token claims were rejected: {}", e.getMessage());
            return ResponseEntity.status(401).body(Map.of("message", "Google sign-in failed"));
        } catch (Exception e) {
            log.error("Google sign-in failed with unexpected error ({})", e.getClass().getSimpleName());
            return ResponseEntity.status(401).body(Map.of("message", "Google sign-in failed"));
        }
    }

    @PostMapping("/google/register")
    public ResponseEntity<?> googleRegister(@RequestBody GoogleBusinessRegistrationRequest request) {
        try {
            Business business = googleSignInService.register(request);
            business.setAccessToken(jwtTokenService.issueBusinessToken(business.getId()));
            return ResponseEntity.status(201).body(business);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(503).body(Map.of("message", "Google sign-in is not configured"));
        } catch (com.sbms.service.DuplicateBusinessEmailException e) {
            return ResponseEntity.status(409).body(Map.of("message", "A business account already uses this email"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(401).body(Map.of("message", "Google sign-in failed"));
        }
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

    @GetMapping("/business/{id}/logo")
    public ResponseEntity<?> getBusinessLogo(@PathVariable Long id) {
        return businessLogoRepository.findById(id)
                .<ResponseEntity<?>>map(logo -> ResponseEntity.ok(Map.of(
                        "contentType", logo.getContentType(),
                        "logoBase64", Base64.getEncoder().encodeToString(logo.getImageData()))))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/business/{id}/logo")
    public ResponseEntity<?> saveBusinessLogo(@PathVariable Long id, @RequestBody Map<String, String> request) {
        String contentType = request.get("contentType");
        String encoded = request.get("logoBase64");
        if (!("image/jpeg".equals(contentType) || "image/png".equals(contentType) || "image/webp".equals(contentType))
                || encoded == null || encoded.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "A JPEG, PNG or WebP logo is required"));
        }
        try {
            byte[] data = Base64.getDecoder().decode(encoded);
            if (data.length == 0 || data.length > 350_000) {
                return ResponseEntity.badRequest().body(Map.of("message", "Logo must be 350 KB or smaller"));
            }
            BusinessLogo logo = businessLogoRepository.findById(id).orElseGet(BusinessLogo::new);
            logo.setBusinessId(id);
            logo.setContentType(contentType);
            logo.setImageData(data);
            businessLogoRepository.save(logo);
            return ResponseEntity.ok(Map.of("message", "Business logo saved"));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("message", "Logo data is invalid"));
        }
    }

    @DeleteMapping("/business/{id}/logo")
    public ResponseEntity<Void> deleteBusinessLogo(@PathVariable Long id) {
        businessLogoRepository.deleteById(id);
        return ResponseEntity.noContent().build();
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
        businessLogoRepository.deleteById(id);
        boolean deleted = businessService.deleteBusinessAccount(id);
        if (deleted) {
            return ResponseEntity.ok(Map.of("message", "Business account deleted successfully"));
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/business/{id}/change-password")
    public ResponseEntity<?> changePassword(@PathVariable Long id, @RequestBody Map<String, String> request,
                                            @AuthenticationPrincipal Jwt jwt) {
        if (!id.equals(claimAsLong(jwt, "businessId")) || !"OWNER".equals(jwt.getClaimAsString("role"))) {
            return ResponseEntity.status(403).body(Map.of("message", "This account is outside the current session"));
        }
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

    @GetMapping("/session")
    public ResponseEntity<?> session(@AuthenticationPrincipal Jwt jwt) {
        Long businessId = claimAsLong(jwt, "businessId");
        if (businessId == null || !"OWNER".equals(jwt.getClaimAsString("role"))) {
            return ResponseEntity.status(403).body(Map.of("message", "An owner session is required"));
        }
        return businessService.getBusinessById(businessId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.status(401).build());
    }

    private Long claimAsLong(Jwt jwt, String claim) {
        Object value = jwt.getClaims().get(claim);
        return value instanceof Number ? ((Number) value).longValue() : null;
    }
}
