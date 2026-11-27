package com.sbms.controller;

import com.sbms.entity.CommissionWithdrawal;
import com.sbms.entity.Expense;
import com.sbms.entity.Sale;
import com.sbms.entity.SubshopMessage;
import com.sbms.repository.CommissionWithdrawalRepository;
import com.sbms.repository.ExpenseRepository;
import com.sbms.repository.SaleRepository;
import com.sbms.repository.SubshopMessageRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/commissions")
@CrossOrigin(origins = "*")
public class CommissionController {

    private static final double COMMISSION_RATE = 0.03;
    private final SaleRepository saleRepository;
    private final CommissionWithdrawalRepository withdrawalRepository;
    private final ExpenseRepository expenseRepository;
    private final SubshopMessageRepository subshopMessageRepository;

    public CommissionController(SaleRepository saleRepository,
                                CommissionWithdrawalRepository withdrawalRepository,
                                ExpenseRepository expenseRepository,
                                SubshopMessageRepository subshopMessageRepository) {
        this.saleRepository = saleRepository;
        this.withdrawalRepository = withdrawalRepository;
        this.expenseRepository = expenseRepository;
        this.subshopMessageRepository = subshopMessageRepository;
    }

    @GetMapping("/business/{businessId}/employee/{employeeId}/summary")
    public ResponseEntity<Map<String, Object>> summary(@PathVariable Long businessId,
                                                       @PathVariable Long employeeId,
                                                       @RequestParam int year,
                                                       @RequestParam int month) {
        long start = LocalDateTime.of(year, month, 1, 0, 0)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long end = LocalDateTime.of(year, month, 1, 0, 0)
                .plusMonths(1).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1;

        List<Sale> sales = saleRepository.findByBusinessIdAndEmployeeIdAndTimestampMillisBetween(
                businessId, employeeId, start, end);
        double totalSales = sales.stream().mapToDouble(s -> s.getAmountPaidKes() != null ? s.getAmountPaidKes() : 0).sum();
        double earnedCommission = totalSales * COMMISSION_RATE;

        List<CommissionWithdrawal> withdrawals = withdrawalRepository
                .findByBusinessIdAndEmployeeIdOrderByCreatedAtDesc(businessId, employeeId);
        double requested = withdrawals.stream()
                .filter(w -> w.getYearValue() == year && w.getMonthValue() == month)
                .filter(w -> !"REJECTED".equalsIgnoreCase(w.getStatus()))
                .mapToDouble(w -> w.getAmount() != null ? w.getAmount() : 0)
                .sum();
        double available = Math.max(0, earnedCommission - requested);

        Map<String, Object> payload = new HashMap<>();
        payload.put("commissionRate", COMMISSION_RATE);
        payload.put("year", year);
        payload.put("month", month);
        payload.put("totalSales", totalSales);
        payload.put("earnedCommission", earnedCommission);
        payload.put("requestedWithdrawals", requested);
        payload.put("availableToWithdraw", available);
        return ResponseEntity.ok(payload);
    }

    @GetMapping("/business/{businessId}/employee/{employeeId}/withdrawals")
    public ResponseEntity<List<CommissionWithdrawal>> withdrawals(@PathVariable Long businessId,
                                                                  @PathVariable Long employeeId) {
        return ResponseEntity.ok(withdrawalRepository.findByBusinessIdAndEmployeeIdOrderByCreatedAtDesc(businessId, employeeId));
    }

    @GetMapping("/business/{businessId}/withdrawals/pending")
    public ResponseEntity<List<CommissionWithdrawal>> pendingWithdrawals(@PathVariable Long businessId) {
        return ResponseEntity.ok(withdrawalRepository.findByBusinessIdAndStatusOrderByCreatedAtDesc(businessId, "PENDING"));
    }

    @PostMapping("/withdrawals")
    public ResponseEntity<?> requestWithdrawal(@RequestBody CommissionWithdrawal request,
                                               @AuthenticationPrincipal Jwt jwt) {
        Long businessId = claimAsLong(jwt, "businessId");
        Long actorId = claimAsLong(jwt, "actorId");
        String role = jwt.getClaimAsString("role");
        if (request.getBusinessId() == null || request.getEmployeeId() == null
                || request.getAmount() == null || request.getAmount() <= 0
                || request.getYearValue() == null || request.getMonthValue() == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "businessId, employeeId, amount, yearValue and monthValue are required"));
        }
        if (businessId == null || !businessId.equals(request.getBusinessId())
                || ("SUBSHOP".equals(role) && (actorId == null || !actorId.equals(request.getEmployeeId())))) {
            return ResponseEntity.status(403).body(Map.of("error", "Withdrawal is outside this session"));
        }
        request.setId(null);
        request.setStatus("PENDING");
        CommissionWithdrawal saved = withdrawalRepository.save(request);
        SubshopMessage msg = new SubshopMessage();
        msg.setBusinessId(saved.getBusinessId());
        msg.setEmployeeId(saved.getEmployeeId());
        msg.setSenderName("Subshop");
        msg.setSenderRole("SUBSHOP");
        msg.setMessageType("COMMISSION");
        msg.setMessageText("Commission withdrawal request (KES "
                + String.format("%.2f", saved.getAmount()) + ") submitted.");
        msg.setReadByOwner(false);
        msg.setReadByEmployee(true);
        subshopMessageRepository.save(msg);
        return ResponseEntity.ok(saved);
    }

    private Long claimAsLong(Jwt jwt, String claim) {
        Object value = jwt.getClaims().get(claim);
        return value instanceof Number ? ((Number) value).longValue() : null;
    }

    @PutMapping("/withdrawals/{id}/mark-paid")
    public ResponseEntity<?> markPaid(@PathVariable Long id) {
        return withdrawalRepository.findById(id).map(w -> {
            w.setStatus("PAID");
            w.setReviewedAt(Instant.now());
            CommissionWithdrawal saved = withdrawalRepository.save(w);
            addCommissionExpense(saved);
            notifySubshop(saved, true);
            return ResponseEntity.ok(saved);
        }).orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/withdrawals/{id}/review")
    public ResponseEntity<?> reviewWithdrawal(@PathVariable Long id, @RequestBody CommissionReviewRequest request) {
        return withdrawalRepository.findById(id).map(w -> {
            boolean approved = request != null && Boolean.TRUE.equals(request.getApproved());
            String reason = request != null ? request.getReason() : null;
            w.setStatus(approved ? "PAID" : "REJECTED");
            w.setDecisionReason(reason);
            w.setReviewedAt(Instant.now());
            CommissionWithdrawal saved = withdrawalRepository.save(w);
            if (approved) {
                addCommissionExpense(saved);
            }
            notifySubshop(saved, approved);
            return ResponseEntity.ok(saved);
        }).orElse(ResponseEntity.notFound().build());
    }

    private void addCommissionExpense(CommissionWithdrawal withdrawal) {
        if (withdrawal.getAmount() == null || withdrawal.getAmount() <= 0) return;
        Expense expense = new Expense();
        expense.setBusinessId(withdrawal.getBusinessId());
        expense.setCategory("Commission");
        expense.setDescription("Commission payout for subshop employee #" + withdrawal.getEmployeeId()
                + " (withdrawal #" + withdrawal.getId() + ")");
        expense.setAmount(BigDecimal.valueOf(withdrawal.getAmount()));
        expense.setExpenseDate(LocalDateTime.now());
        expenseRepository.save(expense);
    }

    private void notifySubshop(CommissionWithdrawal withdrawal, boolean approved) {
        SubshopMessage msg = new SubshopMessage();
        msg.setBusinessId(withdrawal.getBusinessId());
        msg.setEmployeeId(withdrawal.getEmployeeId());
        msg.setSenderName("Owner");
        msg.setSenderRole("OWNER");
        msg.setMessageType("COMMISSION");
        String reason = withdrawal.getDecisionReason();
        if (approved) {
            msg.setMessageText("Commission payout approved for KES "
                    + String.format("%.2f", withdrawal.getAmount())
                    + ". Tap notifications to continue.");
        } else {
            String suffix = (reason == null || reason.trim().isEmpty()) ? "" : " Reason: " + reason.trim();
            msg.setMessageText("Commission payout request was not approved." + suffix);
        }
        msg.setReadByOwner(true);
        msg.setReadByEmployee(false);
        subshopMessageRepository.save(msg);
    }

    public static class CommissionReviewRequest {
        private Boolean approved;
        private String reason;

        public Boolean getApproved() { return approved; }
        public void setApproved(Boolean approved) { this.approved = approved; }
        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
    }
}
