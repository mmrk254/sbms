package com.sbms.controller;

import com.sbms.dto.SaleDto;
import com.sbms.dto.SaleRequestDto;
import com.sbms.service.SaleService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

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
    public ResponseEntity<List<SaleDto>> getAllSales(@PathVariable Long businessId) {
        return ResponseEntity.ok(saleService.getAllSalesForBusiness(businessId));
    }

    /**
     * Get today's sales for a business
     * GET /api/sales/{businessId}/today
     */
    @GetMapping("/{businessId}/today")
    public ResponseEntity<List<SaleDto>> getTodaySales(@PathVariable Long businessId) {
        long now = System.currentTimeMillis();
        long start = now - (now % (24L * 60 * 60 * 1000));
        long end = start + (24L * 60 * 60 * 1000);
        return ResponseEntity.ok(saleService.getSalesForBusinessOnDay(businessId, start, end));
    }

    /**
     * Record a new sale
     * POST /api/sales
     * Body: SaleRequestDto with businessId, productId, customerName, quantity, amountPaidKes, category, receiptUriString
     */
    @PostMapping
    public ResponseEntity<SaleDto> addSale(@RequestBody SaleRequestDto request) {
        try {
            SaleDto created = saleService.addSale(request);
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Delete a sale by ID
     * DELETE /api/sales/{id}
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteSale(@PathVariable Long id) {
        saleService.deleteSale(id);
        return ResponseEntity.noContent().build();
    }
}