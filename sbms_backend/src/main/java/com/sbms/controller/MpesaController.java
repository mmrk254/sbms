package com.sbms.controller;

import com.sbms.service.MpesaService;
import com.sbms.service.CustomerOrderService;
import com.sbms.dto.mpesa.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/payments/mpesa")
@CrossOrigin(origins = "*")
public class MpesaController {

    @Autowired
    private MpesaService mpesaService;

    @Autowired
    private CustomerOrderService customerOrderService;

    @PostMapping("/stk-push")
    public ResponseEntity<StkPushInitResponse> initiateStkPush(
            @RequestBody StkPushRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        try {
            // Validate request
            if (request.getBusinessId() == null) {
                StkPushInitResponse errorResponse = new StkPushInitResponse();
                errorResponse.setStatus("Failed");
                errorResponse.setErrorMessage("Business ID is required");
                return ResponseEntity.badRequest().body(errorResponse);
            }

            if (request.getAmount() <= 0) {
                StkPushInitResponse errorResponse = new StkPushInitResponse();
                errorResponse.setStatus("Failed");
                errorResponse.setErrorMessage("Amount must be greater than 0");
                return ResponseEntity.badRequest().body(errorResponse);
            }

            if (jwt == null) {
                if (request.getOrderId() == null) {
                    return ResponseEntity.status(401).body(errorResponse("A valid order is required"));
                }
                var order = customerOrderService.findOrderById(request.getOrderId()).orElse(null);
                if (order == null || !order.getBusinessId().equals(request.getBusinessId())
                        || !"Mpesa".equalsIgnoreCase(order.getPaymentMethod())
                        || !"PENDING".equalsIgnoreCase(order.getPaymentStatus())
                        || (int) Math.ceil(order.getTotalAmountKes().doubleValue()) != (int) Math.ceil(request.getAmount())) {
                    return ResponseEntity.badRequest().body(errorResponse("Payment details do not match the order"));
                }
            } else {
                Long tokenBusinessId = claimAsLong(jwt, "businessId");
                Long actorId = claimAsLong(jwt, "actorId");
                if (tokenBusinessId == null || !tokenBusinessId.equals(request.getBusinessId())
                        || ("SUBSHOP".equals(jwt.getClaimAsString("role"))
                        && (actorId == null || !actorId.equals(request.getEmployeeId())))) {
                    return ResponseEntity.status(403).body(errorResponse("Payment is outside this session"));
                }
            }

            if (request.getPhone() == null || !request.getPhone().matches("^254\\d{9}$")) {
                StkPushInitResponse errorResponse = new StkPushInitResponse();
                errorResponse.setStatus("Failed");
                errorResponse.setErrorMessage("Phone number must be in format 254XXXXXXXXX");
                return ResponseEntity.badRequest().body(errorResponse);
            }

            System.out.println("Initiating STK Push for business: " + request.getBusinessId() +
                    ", amount: " + request.getAmount() + ", phone: " + request.getPhone());

            StkPushInitResponse response = mpesaService.initiateStkPush(request);
            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            e.printStackTrace();
            StkPushInitResponse errorResponse = new StkPushInitResponse();
            errorResponse.setStatus("Failed");
            errorResponse.setErrorMessage("Invalid request: " + e.getMessage());
            return ResponseEntity.badRequest().body(errorResponse);

        } catch (Exception e) {
            e.printStackTrace();
            StkPushInitResponse errorResponse = new StkPushInitResponse();
            errorResponse.setStatus("Failed");
            errorResponse.setErrorMessage("Server error: " + e.getMessage());
            return ResponseEntity.status(500).body(errorResponse);
        }
    }

    private Long claimAsLong(Jwt jwt, String claim) {
        Object value = jwt.getClaims().get(claim);
        return value instanceof Number ? ((Number) value).longValue() : null;
    }

    private StkPushInitResponse errorResponse(String message) {
        StkPushInitResponse response = new StkPushInitResponse();
        response.setStatus("Failed");
        response.setErrorMessage(message);
        return response;
    }

    @GetMapping("/stk-status")
    public ResponseEntity<StkPushStatusResponse> getStkStatus(
            @RequestParam String checkoutRequestId,
            @AuthenticationPrincipal Jwt jwt) {
        try {
            if (checkoutRequestId == null || checkoutRequestId.trim().isEmpty()) {
                StkPushStatusResponse errorResponse = new StkPushStatusResponse();
                errorResponse.setStatus("Failed");
                errorResponse.setResultDesc("CheckoutRequestId is required");
                return ResponseEntity.badRequest().body(errorResponse);
            }

            if (jwt != null) {
                Long tokenBusinessId = claimAsLong(jwt, "businessId");
                if (tokenBusinessId == null || !mpesaService.checkoutBelongsToBusiness(checkoutRequestId, tokenBusinessId)) {
                    return ResponseEntity.status(403).build();
                }
            } else if (!mpesaService.isOrderCheckout(checkoutRequestId)) {
                return ResponseEntity.status(403).build();
            }

            StkPushStatusResponse response = mpesaService.queryStkStatus(checkoutRequestId);
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            e.printStackTrace();
            StkPushStatusResponse errorResponse = new StkPushStatusResponse();
            errorResponse.setStatus("Failed");
            errorResponse.setResultDesc("Error querying status: " + e.getMessage());
            return ResponseEntity.status(500).body(errorResponse);
        }
    }

    /**
     * Callback endpoint for M-Pesa to send payment results
     * M-Pesa will POST to this endpoint when payment is completed/cancelled
     */
    @PostMapping("/callback")
    public ResponseEntity<Map<String, String>> mpesaCallback(@RequestBody Map<String, Object> callbackData) {
        try {
            System.out.println("=== M-Pesa Callback Received ===");
            System.out.println(callbackData);

            // Process the callback
            mpesaService.processCallback(callbackData);

            // Return success response to M-Pesa
            return ResponseEntity.ok(Map.of(
                    "ResultCode", "0",
                    "ResultDesc", "Accepted"
            ));

        } catch (Exception e) {
            System.err.println("Error processing M-Pesa callback: " + e.getMessage());
            e.printStackTrace();

            // Still return success to M-Pesa to avoid retries
            return ResponseEntity.ok(Map.of(
                    "ResultCode", "0",
                    "ResultDesc", "Accepted"
            ));
        }
    }

    /**
     * Test endpoint to verify M-Pesa integration is working
     */
    @GetMapping("/test")
    public ResponseEntity<Map<String, String>> testEndpoint() {
        return ResponseEntity.ok(Map.of(
                "status", "ok",
                "message", "M-Pesa endpoint is accessible"
        ));
    }
}
