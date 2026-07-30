package com.sbms.service;

import com.sbms.dto.SaleDto;
import com.sbms.dto.SaleRequestDto;
import com.sbms.entity.Employee;
import com.sbms.entity.Product;
import com.sbms.entity.Sale;
import com.sbms.entity.Payment;
import com.sbms.repository.EmployeeRepository;
import com.sbms.repository.PaymentRepository;
import com.sbms.repository.ProductRepository;
import com.sbms.repository.SaleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class SaleService {

    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final PaymentRepository paymentRepository;
    private final EmployeeRepository employeeRepository;

    public SaleService(SaleRepository saleRepository,
                       ProductRepository productRepository,
                       PaymentRepository paymentRepository,
                       EmployeeRepository employeeRepository) {
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
        this.paymentRepository = paymentRepository;
        this.employeeRepository = employeeRepository;
    }

    /**
     * Get all sales for a business
     */
    public List<SaleDto> getAllSalesForBusiness(Long businessId) {
        return saleRepository.findByBusinessIdOrderByTimestampMillisDesc(businessId)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    public List<SaleDto> getAllSalesForEmployee(Long businessId, Long employeeId) {
        return saleRepository.findByBusinessIdAndEmployeeIdOrderByTimestampMillisDesc(businessId, employeeId)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    /**
     * Get sales for a business within a time range
     */
    public List<SaleDto> getSalesForBusinessOnDay(Long businessId, Long start, Long end) {
        return saleRepository.findSalesForBusinessOnDay(businessId, start, end)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    public List<SaleDto> getSalesForEmployeeOnDay(Long businessId, Long employeeId, Long start, Long end) {
        return saleRepository.findSalesForEmployeeOnDay(businessId, employeeId, start, end)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    /**
     * Add a new sale and REDUCE STOCK automatically
     */
    @Transactional
    public SaleDto addSale(SaleRequestDto request) {
        if (request.getReferenceNumber() != null && !request.getReferenceNumber().trim().isEmpty()) {
            Optional<Sale> existing = saleRepository.findByBusinessIdAndReferenceNumber(
                    request.getBusinessId(), request.getReferenceNumber().trim());
            if (existing.isPresent()) {
                return toDto(existing.get());
            }
        }
        System.out.println("📝 Creating new sale...");
        System.out.println("   Product ID: " + request.getProductId());
        System.out.println("   Quantity: " + request.getQuantity());
        System.out.println("   Business ID: " + request.getBusinessId());

        // Validate request
        if (request.getProductId() == null) {
            throw new IllegalArgumentException("Product ID is required");
        }
        if (request.getQuantity() == null || request.getQuantity() <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than 0");
        }

        // ✅ STEP 1: Find the product
        Optional<Product> productOpt = productRepository.findById(request.getProductId());
        if (!productOpt.isPresent()) {
            throw new IllegalArgumentException("Product not found with ID: " + request.getProductId());
        }

        Product product = productOpt.get();
        Integer currentStock = product.getStock();
        Integer quantitySold = request.getQuantity();

        System.out.println("   Product: " + product.getName());
        System.out.println("   Current Stock: " + currentStock);

        // ✅ STEP 2: Validate stock availability
        if (currentStock == null || currentStock < quantitySold) {
            String errorMsg = String.format(
                    "Insufficient stock for product '%s'. Available: %d, Requested: %d",
                    product.getName(),
                    currentStock != null ? currentStock : 0,
                    quantitySold
            );
            System.out.println("❌ " + errorMsg);
            throw new IllegalArgumentException(errorMsg);
        }

        // ✅ STEP 3: Reduce stock
        int newStock = currentStock - quantitySold;
        product.setStock(newStock);
        productRepository.save(product);

        System.out.println("✅ Stock reduced successfully!");
        System.out.println("   Old Stock: " + currentStock);
        System.out.println("   Quantity Sold: " + quantitySold);
        System.out.println("   New Stock: " + newStock);

        // ✅ STEP 4: Create and save the sale
        Sale sale = new Sale();
        sale.setBusinessId(request.getBusinessId());
        sale.setProductId(request.getProductId());
        sale.setEmployeeId(request.getEmployeeId());
        sale.setCustomerName(request.getCustomerName());
        sale.setPaymentMethod(request.getPaymentMethod());
        sale.setReferenceNumber(request.getReferenceNumber());
        sale.setQuantity(request.getQuantity());
        sale.setAmountPaidKes(request.getAmountPaidKes());
        sale.setCategory(request.getCategory());
        sale.setReceiptUriString(request.getReceiptUriString());
        sale.setTimestampMillis(System.currentTimeMillis());

        Sale savedSale = saleRepository.save(sale);
        recordPaymentForSale(savedSale);

        System.out.println("✅ Sale created with ID: " + savedSale.getId());
        System.out.println("=====================================\n");

        return toDto(savedSale);
    }

    /**
     * Delete a sale and RESTORE STOCK automatically
     */
    @Transactional
    public void deleteSale(Long id) {
        System.out.println("🗑️ Deleting sale with ID: " + id);

        Optional<Sale> saleOpt = saleRepository.findById(id);
        if (!saleOpt.isPresent()) {
            throw new IllegalArgumentException("Sale not found with ID: " + id);
        }

        Sale sale = saleOpt.get();
        Long productId = sale.getProductId();
        Integer quantity = sale.getQuantity();

        System.out.println("   Product ID: " + productId);
        System.out.println("   Quantity to restore: " + quantity);

        // ✅ STEP 1: Restore stock if product exists
        if (productId != null && quantity != null) {
            Optional<Product> productOpt = productRepository.findById(productId);
            if (productOpt.isPresent()) {
                Product product = productOpt.get();
                Integer currentStock = product.getStock();

                if (currentStock != null) {
                    int newStock = currentStock + quantity;
                    product.setStock(newStock);
                    productRepository.save(product);

                    System.out.println("✅ Stock restored successfully!");
                    System.out.println("   Product: " + product.getName());
                    System.out.println("   Old Stock: " + currentStock);
                    System.out.println("   Quantity Restored: " + quantity);
                    System.out.println("   New Stock: " + newStock);
                } else {
                    System.out.println("⚠️ Product stock is null, cannot restore");
                }
            } else {
                System.out.println("⚠️ Product not found, cannot restore stock");
            }
        }

        // ✅ STEP 2: Delete the sale
        saleRepository.deleteById(id);
        System.out.println("✅ Sale deleted successfully");
        System.out.println("=====================================\n");
    }

    /**
     * Convert Sale entity to DTO
     */
    private SaleDto toDto(Sale sale) {
        SaleDto dto = new SaleDto();
        dto.setId(sale.getId());
        dto.setBusinessId(sale.getBusinessId());
        dto.setProductId(sale.getProductId());
        dto.setEmployeeId(sale.getEmployeeId());
        dto.setEmployeeName(resolveEmployeeName(sale));
        dto.setCustomerName(sale.getCustomerName());
        dto.setPaymentMethod(sale.getPaymentMethod());
        dto.setReferenceNumber(sale.getReferenceNumber());
        dto.setQuantity(sale.getQuantity());
        dto.setAmountPaidKes(sale.getAmountPaidKes());
        dto.setCategory(sale.getCategory());
        dto.setReceiptUriString(sale.getReceiptUriString());
        dto.setTimestampMillis(sale.getTimestampMillis());
        dto.setCreatedAt(sale.getCreatedAt());
        dto.setUpdatedAt(sale.getUpdatedAt());
        return dto;
    }

    private String resolveEmployeeName(Sale sale) {
        if (sale == null || sale.getEmployeeId() == null || sale.getEmployeeId() <= 0) {
            return null;
        }
        Optional<Employee> employee = employeeRepository.findByIdAndBusinessId(sale.getEmployeeId(), sale.getBusinessId());
        return employee.map(Employee::getFullName).orElse(null);
    }

    private void recordPaymentForSale(Sale sale) {
        if (sale == null || sale.getAmountPaidKes() == null || sale.getAmountPaidKes() <= 0) return;
        try {
            Payment payment = null;
            String ref = sale.getReferenceNumber();
            if (ref != null && !ref.trim().isEmpty()) {
                payment = paymentRepository.findByBusinessIdAndReferenceNumber(sale.getBusinessId(), ref).orElse(null);
            }
            if (payment == null) payment = new Payment();
            payment.setBusinessId(sale.getBusinessId());
            payment.setCustomerName(sale.getCustomerName() != null ? sale.getCustomerName() : "Customer");
            payment.setAmount(java.math.BigDecimal.valueOf(sale.getAmountPaidKes()));
            payment.setPaymentMethod(sale.getPaymentMethod() != null ? sale.getPaymentMethod() : "Cash");
            payment.setReferenceNumber(ref);
            payment.setSaleId(sale.getId());
            payment.setPaymentDate(java.time.LocalDateTime.now());
            paymentRepository.save(payment);
        } catch (Exception ignored) {
        }
    }
}
