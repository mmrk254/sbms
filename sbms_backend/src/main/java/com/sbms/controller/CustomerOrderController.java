package com.sbms.controller;

import com.sbms.dto.CustomerOrderCreateRequestDto;
import com.sbms.dto.CustomerOrderPaymentPaidRequestDto;
import com.sbms.dto.CustomerOrderShippingStatusRequestDto;
import com.sbms.entity.CustomerOrder;
import com.sbms.service.CustomerOrderService;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Map;

@RestController
@CrossOrigin(origins = "*")
@RequestMapping("/api/orders")
public class CustomerOrderController {

    private final CustomerOrderService orderService;

    public CustomerOrderController(CustomerOrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public CustomerOrder create(@RequestBody CustomerOrderCreateRequestDto request) {
        return orderService.createOrder(request);
    }

    @PutMapping("/{orderId}/mpesa/paid")
    public CustomerOrder mpesaPaid(@PathVariable Long orderId,
                                      @RequestBody CustomerOrderPaymentPaidRequestDto request) {
        return orderService.markMpesaPaid(orderId, request);
    }

    @PutMapping("/{orderId}/admin/confirm")
    public CustomerOrder adminConfirm(@PathVariable Long orderId, @AuthenticationPrincipal Jwt jwt) {
        requireOwnerOrder(orderId, jwt);
        return orderService.adminConfirm(orderId);
    }

    @PutMapping("/{orderId}/admin/shipping-status")
    public CustomerOrder setShippingStatus(@PathVariable Long orderId,
                                            @RequestBody CustomerOrderShippingStatusRequestDto request,
                                            @AuthenticationPrincipal Jwt jwt) {
        requireOwnerOrder(orderId, jwt);
        return orderService.adminSetShippingStatus(orderId, request);
    }

    @PutMapping("/{orderId}/admin/complete")
    public CustomerOrder adminComplete(@PathVariable Long orderId, @AuthenticationPrincipal Jwt jwt) {
        requireOwnerOrder(orderId, jwt);
        return orderService.adminComplete(orderId);
    }

    @GetMapping("/business/{businessId}")
    public List<CustomerOrder> getOrdersForBusiness(@PathVariable Long businessId) {
        return orderService.getOrdersForBusiness(businessId);
    }

    @GetMapping("/track")
    public List<CustomerOrder> trackOrders(@RequestParam Long businessId,
                                           @RequestParam String customerPhone) {
        return orderService.trackOrders(businessId, customerPhone);
    }

    @PutMapping("/{orderId}/customer/confirm-received")
    public CustomerOrder customerConfirmReceived(@PathVariable Long orderId) {
        return orderService.customerConfirmReceived(orderId);
    }

    @PostMapping("/{orderId}/feedback")
    public CustomerOrder submitFeedback(@PathVariable Long orderId,
                                        @RequestBody Map<String, String> request) {
        return orderService.saveFeedback(orderId, request.get("feedbackText"));
    }

    private void requireOwnerOrder(Long orderId, Jwt jwt) {
        Object businessClaim = jwt.getClaims().get("businessId");
        Long businessId = businessClaim instanceof Number ? ((Number) businessClaim).longValue() : null;
        if (!"OWNER".equals(jwt.getClaimAsString("role"))
                || orderService.findOrderById(orderId).map(order -> !order.getBusinessId().equals(businessId)).orElse(true)) {
            throw new org.springframework.security.access.AccessDeniedException("Order is outside this owner session");
        }
    }
}

