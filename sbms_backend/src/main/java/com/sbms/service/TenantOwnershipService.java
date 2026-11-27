package com.sbms.service;

import com.sbms.repository.CommissionWithdrawalRepository;
import com.sbms.repository.CustomerOrderRepository;
import com.sbms.repository.ExpenseRepository;
import com.sbms.repository.PaymentRepository;
import com.sbms.repository.SaleRepository;
import com.sbms.repository.SubshopAccountRepository;
import com.sbms.repository.SubshopMessageRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class TenantOwnershipService {
    private static final Pattern EXPENSE = Pattern.compile("^/api/expenses/(\\d+)$");
    private static final Pattern PAYMENT = Pattern.compile("^/api/payments/(\\d+)$");
    private static final Pattern SALE = Pattern.compile("^/api/sales/(\\d+)$");
    private static final Pattern ORDER = Pattern.compile("^/api/orders/(\\d+)/(mpesa/paid|admin/(confirm|shipping-status|complete))$");
    private static final Pattern MESSAGE = Pattern.compile("^/api/messages/(\\d+)/read$");
    private static final Pattern WITHDRAWAL = Pattern.compile("^/api/commissions/withdrawals/(\\d+)/(mark-paid|review)$");
    private static final Pattern SUBSHOP = Pattern.compile("^/api/subshops/(\\d+)$");

    private final ExpenseRepository expenseRepository;
    private final PaymentRepository paymentRepository;
    private final SaleRepository saleRepository;
    private final CustomerOrderRepository orderRepository;
    private final SubshopMessageRepository messageRepository;
    private final CommissionWithdrawalRepository withdrawalRepository;
    private final SubshopAccountRepository subshopRepository;

    public TenantOwnershipService(ExpenseRepository expenseRepository, PaymentRepository paymentRepository,
                                  SaleRepository saleRepository, CustomerOrderRepository orderRepository,
                                  SubshopMessageRepository messageRepository,
                                  CommissionWithdrawalRepository withdrawalRepository,
                                  SubshopAccountRepository subshopRepository) {
        this.expenseRepository = expenseRepository;
        this.paymentRepository = paymentRepository;
        this.saleRepository = saleRepository;
        this.orderRepository = orderRepository;
        this.messageRepository = messageRepository;
        this.withdrawalRepository = withdrawalRepository;
        this.subshopRepository = subshopRepository;
    }

    public Optional<Long> resolveBusinessId(String path, String method, Long currentBusinessId) {
        Matcher matcher;
        if (EXPENSE.matcher(path).matches()) {
            matcher = EXPENSE.matcher(path);
            matcher.matches();
            if (!"GET".equalsIgnoreCase(method) && !"PUT".equalsIgnoreCase(method) && !"DELETE".equalsIgnoreCase(method)) return Optional.empty();
            if ("GET".equalsIgnoreCase(method)) return expenseRepository.findById(id(matcher)).map(entity -> entity.getBusinessId());
            if (currentBusinessId == null) return Optional.empty();
            return expenseRepository.findByIdAndBusinessId(id(matcher), currentBusinessId).map(entity -> entity.getBusinessId());
        }
        if (PAYMENT.matcher(path).matches()) {
            matcher = PAYMENT.matcher(path);
            matcher.matches();
            if (!"GET".equalsIgnoreCase(method) && !"PUT".equalsIgnoreCase(method) && !"DELETE".equalsIgnoreCase(method)) return Optional.empty();
            if ("GET".equalsIgnoreCase(method)) return paymentRepository.findById(id(matcher)).map(entity -> entity.getBusinessId());
            if (currentBusinessId == null) return Optional.empty();
            return paymentRepository.findByIdAndBusinessId(id(matcher), currentBusinessId).map(entity -> entity.getBusinessId());
        }
        if ("DELETE".equalsIgnoreCase(method) && (matcher = SALE.matcher(path)).matches()) {
            return currentBusinessId == null ? Optional.empty()
                    : saleRepository.findByIdAndBusinessId(id(matcher), currentBusinessId)
                    .map(entity -> entity.getBusinessId());
        }
        if ((matcher = ORDER.matcher(path)).matches()) {
            return orderRepository.findById(id(matcher)).map(entity -> entity.getBusinessId());
        }
        if ((matcher = MESSAGE.matcher(path)).matches()) {
            return messageRepository.findById(id(matcher)).map(entity -> entity.getBusinessId());
        }
        if ((matcher = WITHDRAWAL.matcher(path)).matches()) {
            return withdrawalRepository.findById(id(matcher)).map(entity -> entity.getBusinessId());
        }
        if ((matcher = SUBSHOP.matcher(path)).matches()) {
            return subshopRepository.findById(id(matcher)).map(entity -> entity.getBusinessId());
        }
        return Optional.empty();
    }

    public boolean isDirectResourcePath(String path, String method) {
        return EXPENSE.matcher(path).matches() || PAYMENT.matcher(path).matches()
                || ("DELETE".equalsIgnoreCase(method) && SALE.matcher(path).matches())
                || ("PUT".equalsIgnoreCase(method) && ORDER.matcher(path).matches()
                    && path.matches("^/api/orders/\\d+/mpesa/paid$"))
                || ("PUT".equalsIgnoreCase(method) && MESSAGE.matcher(path).matches())
                || WITHDRAWAL.matcher(path).matches() || SUBSHOP.matcher(path).matches();
    }

    private Long id(Matcher matcher) {
        return Long.valueOf(matcher.group(1));
    }
}
