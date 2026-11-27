package com.sbms.controller;

import com.sbms.dto.SaleDto;
import com.sbms.dto.SaleRequestDto;
import com.sbms.service.SaleService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sales")
@CrossOrigin(origins = "*") // Allow Android app to connect
public class SaleController {

    private final SaleService saleService;

    public SaleController(SaleService saleService) {
        this.saleService = saleService;
    }

    /**
     * Get all sales for a business
     * GET /api/sales/{businessId}
     */
    @GetMapping("/{businessId}")
    public ResponseEntity<List<SaleDto>> getAllSales(
            @PathVariable Long businessId,
            @RequestParam(required = false) Long employeeId) {
        if (employeeId != null) {
            return ResponseEntity.ok(saleService.getAllSalesForEmployee(businessId, employeeId));
        }
        return ResponseEntity.ok(saleService.getAllSalesForBusiness(businessId));
    }

    /**
     * Get today's sales for a business
     * GET /api/sales/{businessId}/today
     */
    @GetMapping("/{businessId}/today")
    public ResponseEntity<List<SaleDto>> getTodaySales(
            @PathVariable Long businessId,
            @RequestParam(required = false) Long employeeId) {
        long now = System.currentTimeMillis();
        long start = now - (now % (24L * 60 * 60 * 1000));
        long end = start + (24L * 60 * 60 * 1000);
        if (employeeId != null) {
            return ResponseEntity.ok(saleService.getSalesForEmployeeOnDay(businessId, employeeId, start, end));
        }
        return ResponseEntity.ok(saleService.getSalesForBusinessOnDay(businessId, start, end));
    }

    /**
     * Get total sales for a business
     * GET /api/sales/{businessId}/total
     */
    @GetMapping("/{businessId}/total")
    public ResponseEntity<Map<String, Double>> getTotalSales(@PathVariable Long businessId) {
        List<SaleDto> sales = saleService.getAllSalesForBusiness(businessId);
        double total = sales.stream()
                .mapToDouble(SaleDto::getAmountPaidKes)
                .sum();
        Map<String, Double> response = new HashMap<>();
        response.put("totalSales", total);
        return ResponseEntity.ok(response);
    }

    /**
     * Record a new sale - AUTOMATICALLY REDUCES STOCK
     * POST /api/sales
     * Body: SaleRequestDto with businessId, productId, customerName, quantity, amountPaidKes, category, receiptUriString
     */
    @PostMapping
    public ResponseEntity<?> addSale(@RequestBody SaleRequestDto request, @AuthenticationPrincipal Jwt jwt) {
        Long businessId = claimAsLong(jwt, "businessId");
        Long actorId = claimAsLong(jwt, "actorId");
        String role = jwt.getClaimAsString("role");
        if (businessId == null || !businessId.equals(request.getBusinessId())
                || ("SUBSHOP".equals(role) && (actorId == null || !actorId.equals(request.getEmployeeId())))) {
            return ResponseEntity.status(403).body(Map.of("error", "Sale is outside this session"));
        }
        try {
            // ✅ addSale method now handles stock reduction automatically
            SaleDto created = saleService.addSale(request);
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (IllegalArgumentException e) {
            // Handle insufficient stock or invalid data
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
        } catch (Exception e) {
            Map<String, String> error = new HashMap<>();
            error.put("error", "Error creating sale: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }

    private Long claimAsLong(Jwt jwt, String claim) {
        Object value = jwt.getClaims().get(claim);
        return value instanceof Number ? ((Number) value).longValue() : null;
    }

    /**
     * Delete a sale by ID - AUTOMATICALLY RESTORES STOCK
     * DELETE /api/sales/{id}
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteSale(@PathVariable Long id) {
        try {
            // ✅ deleteSale method now handles stock restoration automatically
            saleService.deleteSale(id);
            return ResponseEntity.noContent().build();
        } catch (Exception e) {
            Map<String, String> error = new HashMap<>();
            error.put("error", "Error deleting sale: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
        }
    }
}
