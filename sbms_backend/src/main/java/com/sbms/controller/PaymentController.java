package com.sbms.controller;

import com.sbms.dto.PaymentDto;
import com.sbms.dto.PaymentRequestDto;
import com.sbms.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
@CrossOrigin(origins = "*")
public class PaymentController {

    @Autowired
    private PaymentService paymentService;

    /**
     * Get all payments for a business
     */
    @GetMapping("/business/{businessId}")
    public ResponseEntity<List<PaymentDto>> getAllPayments(@PathVariable Long businessId) {
        List<PaymentDto> payments = paymentService.getAllPaymentsByBusiness(businessId);
        return ResponseEntity.ok(payments);
    }

    /**
     * Get payments by date range
     */
    @GetMapping("/business/{businessId}/range")
    public ResponseEntity<List<PaymentDto>> getPaymentsByDateRange(
            @PathVariable Long businessId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        List<PaymentDto> payments = paymentService.getPaymentsByDateRange(businessId, startDate, endDate);
        return ResponseEntity.ok(payments);
    }

    /**
     * Get total payments for a business
     */
    @GetMapping("/business/{businessId}/total")
    public ResponseEntity<Map<String, Double>> getTotalPayments(@PathVariable Long businessId) {
        Double total = paymentService.getTotalPayments(businessId);
        return ResponseEntity.ok(Map.of("totalPayments", total));
    }

    /**
     * Get a specific payment by ID
     */
    @GetMapping("/{id}")
    public ResponseEntity<PaymentDto> getPayment(@PathVariable Long id) {
        return paymentService.getPaymentById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Create a new payment
     */
    @PostMapping("/business/{businessId}")
    public ResponseEntity<PaymentDto> createPayment(
            @PathVariable Long businessId,
            @Valid @RequestBody PaymentRequestDto requestDto) {
        PaymentDto createdPayment = paymentService.createPayment(businessId, requestDto);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdPayment);
    }

    /**
     * Update an existing payment
     */
    @PutMapping("/{id}")
    public ResponseEntity<PaymentDto> updatePayment(
            @PathVariable Long id,
            @Valid @RequestBody PaymentRequestDto requestDto) {
        return paymentService.updatePayment(id, requestDto)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Delete a payment
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePayment(@PathVariable Long id) {
        boolean deleted = paymentService.deletePayment(id);
        return deleted ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }
}