package com.sbms.service;

import com.sbms.dto.CustomerOrderCreateRequestDto;
import com.sbms.dto.CustomerOrderItemRequestDto;
import com.sbms.dto.CustomerOrderPaymentPaidRequestDto;
import com.sbms.dto.CustomerOrderShippingStatusRequestDto;
import com.sbms.entity.CustomerOrder;
import com.sbms.entity.CustomerOrderItem;
import com.sbms.entity.SubshopMessage;
import com.sbms.entity.Sale;
import com.sbms.dto.SaleRequestDto;
import com.sbms.repository.CustomerOrderRepository;
import com.sbms.repository.ProductRepository;
import com.sbms.repository.SubshopMessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class CustomerOrderService {

    private final CustomerOrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final SaleService saleService;
    private final SubshopMessageRepository messageRepository;

    public CustomerOrderService(CustomerOrderRepository orderRepository,
                                  ProductRepository productRepository,
                                  SaleService saleService,
                                  SubshopMessageRepository messageRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.saleService = saleService;
        this.messageRepository = messageRepository;
    }

    public CustomerOrder createOrder(CustomerOrderCreateRequestDto request) {
        if (request == null) throw new IllegalArgumentException("Order request is required");
        if (request.getBusinessId() == null) throw new IllegalArgumentException("businessId is required");
        if (request.getCustomerName() == null || request.getCustomerName().isBlank()) {
            throw new IllegalArgumentException("customerName is required");
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new IllegalArgumentException("items are required");
        }

        String paymentMethod = normalizePaymentMethod(request.getPaymentMethod());
        String deliveryType = normalizeDeliveryType(request.getDeliveryType());

        List<CustomerOrderItem> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        for (CustomerOrderItemRequestDto itemReq : request.getItems()) {
            if (itemReq == null || itemReq.getProductId() == null || itemReq.getQuantity() == null) continue;
            if (itemReq.getQuantity() <= 0) throw new IllegalArgumentException("Quantity must be > 0");

            com.sbms.entity.Product product = productRepository.findById(itemReq.getProductId())
                    .orElseThrow(() -> new IllegalArgumentException("Product not found: " + itemReq.getProductId()));

            if (product.getBusinessId() == null || !product.getBusinessId().equals(request.getBusinessId())) {
                throw new IllegalArgumentException("Product does not belong to this business: " + itemReq.getProductId());
            }

            Integer stock = product.getStock();
            if (stock != null && stock < itemReq.getQuantity()) {
                // Validate availability now; final validation still occurs at completion when stock is reduced.
                throw new IllegalArgumentException("Insufficient stock for product '" + product.getName() + "'");
            }

            BigDecimal unitPrice = product.getPrice() != null ? product.getPrice() : BigDecimal.ZERO;
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(itemReq.getQuantity()));
            total = total.add(lineTotal);

            CustomerOrderItem orderItem = new CustomerOrderItem();
            orderItem.setProductId(product.getId());
            orderItem.setProductName(product.getName());
            orderItem.setProductImagePath(product.getImagePath());
            orderItem.setQuantity(itemReq.getQuantity());
            orderItem.setUnitPriceKes(unitPrice);
            orderItem.setCategory(product.getCategory());

            items.add(orderItem);
        }

        CustomerOrder order = new CustomerOrder();
        order.setBusinessId(request.getBusinessId());
        order.setCustomerName(request.getCustomerName());
        order.setCustomerPhone(request.getCustomerPhone());
        order.setDeliveryAddress(request.getDeliveryAddress());
        order.setDeliveryType(deliveryType);
        order.setPaymentMethod(paymentMethod);
        order.setPaymentStatus(paymentMethod.equalsIgnoreCase("Mpesa") ? "PENDING" : "PENDING");
        order.setOrderStatus("PLACED");
        order.setTotalAmountKes(total);
        // Ensure the owning side of the relationship is set (items.order must reference parent).
        for (CustomerOrderItem it : items) {
            it.setOrder(order);
        }
        order.setItems(items);
        order.setReferenceNumber(null);

        CustomerOrder saved = orderRepository.save(order);

        // Notify owner via existing SubshopMessage unread system (employeeId=0 for "customer orders").
        SubshopMessage msg = new SubshopMessage();
        msg.setBusinessId(saved.getBusinessId());
        msg.setEmployeeId(0L);
        msg.setSenderName("Customer");
        msg.setSenderRole("CUSTOMER");
        msg.setMessageType("TEXT");
        msg.setMessageText("New customer order placed (ID " + saved.getId() + ") for " + saved.getCustomerName());
        msg.setReadByOwner(false);
        messageRepository.save(msg);

        return saved;
    }

    public CustomerOrder markMpesaPaid(Long orderId, CustomerOrderPaymentPaidRequestDto request) {
        CustomerOrder order = getOrderOrThrow(orderId);
        if (order.getPaymentMethod() == null || !order.getPaymentMethod().equalsIgnoreCase("Mpesa")) {
            throw new IllegalArgumentException("Order is not Mpesa-paid");
        }
        if (request == null || request.getReferenceNumber() == null || request.getReferenceNumber().isBlank()) {
            throw new IllegalArgumentException("referenceNumber is required");
        }
        order.setReferenceNumber(request.getReferenceNumber());
        order.setPaymentStatus("PAID");
        order.setUpdatedAt(LocalDateTime.now());
        return orderRepository.save(order);
    }

    @Transactional
    public CustomerOrder adminConfirm(Long orderId) {
        CustomerOrder order = getOrderOrThrow(orderId);
        if ("COMPLETED".equalsIgnoreCase(order.getOrderStatus())) return order;

        if (order.getPaymentMethod() != null && order.getPaymentMethod().equalsIgnoreCase("Mpesa")) {
            if (!"PAID".equalsIgnoreCase(order.getPaymentStatus())) {
                throw new IllegalArgumentException("Payment is not confirmed yet");
            }
        }

        order.setOrderStatus("CONFIRMED");
        return orderRepository.save(order);
    }

    @Transactional
    public CustomerOrder adminSetShippingStatus(Long orderId, CustomerOrderShippingStatusRequestDto request) {
        CustomerOrder order = getOrderOrThrow(orderId);
        if (request == null || request.getShippingStatus() == null) {
            throw new IllegalArgumentException("shippingStatus is required");
        }
        String shippingStatus = request.getShippingStatus().trim().toUpperCase();

        if ("DELIVERY".equalsIgnoreCase(order.getDeliveryType())) {
            if (!"DISPATCHED".equals(shippingStatus)) {
                throw new IllegalArgumentException("Delivery orders must be DISPATCHED");
            }
        } else {
            if (!"READY_FOR_PICKUP".equals(shippingStatus)) {
                throw new IllegalArgumentException("Pickup orders must be READY_FOR_PICKUP");
            }
        }

        order.setOrderStatus(shippingStatus);
        return orderRepository.save(order);
    }

    @Transactional
    public CustomerOrder adminComplete(Long orderId) {
        CustomerOrder order = getOrderOrThrow(orderId);
        if ("COMPLETED".equalsIgnoreCase(order.getOrderStatus())) return order;

        // Record sales + reduce stock using existing SaleService.
        if (order.getItems() != null) {
            for (CustomerOrderItem item : order.getItems()) {
                SaleRequestDto saleReq = new SaleRequestDto();
                saleReq.setBusinessId(order.getBusinessId());
                saleReq.setProductId(item.getProductId());
                saleReq.setEmployeeId(null);
                saleReq.setCustomerName(order.getCustomerName());
                saleReq.setPaymentMethod(order.getPaymentMethod());
                saleReq.setReferenceNumber(order.getPaymentMethod() != null && order.getPaymentMethod().equalsIgnoreCase("Mpesa")
                        ? order.getReferenceNumber()
                        : null);
                saleReq.setQuantity(item.getQuantity());
                saleReq.setAmountPaidKes(item.getUnitPriceKes().doubleValue() * item.getQuantity());
                saleReq.setCategory(item.getCategory());
                saleReq.setReceiptUriString(null);
                saleService.addSale(saleReq);
            }
        }

        order.setCompletedAt(Instant.now());
        order.setOrderStatus("COMPLETED");
        if ("Cash".equalsIgnoreCase(order.getPaymentMethod()) && !"PAID".equalsIgnoreCase(order.getPaymentStatus())) {
            order.setPaymentStatus("PAID");
        }
        CustomerOrder saved = orderRepository.save(order);
        notifyOwnerOrderCompleted(saved, "Order completed by admin");
        return saved;
    }

    public List<CustomerOrder> getOrdersForBusiness(Long businessId) {
        return orderRepository.findByBusinessIdOrderByCreatedAtDesc(businessId);
    }

    public Optional<CustomerOrder> findOrderById(Long orderId) {
        return orderRepository.findById(orderId);
    }

    public List<CustomerOrder> trackOrders(Long businessId, String customerPhone) {
        if (businessId == null) throw new IllegalArgumentException("businessId is required");
        if (customerPhone == null || customerPhone.isBlank()) {
            throw new IllegalArgumentException("customerPhone is required");
        }
        return orderRepository.findByBusinessIdAndCustomerPhoneOrderByCreatedAtDesc(businessId, customerPhone.trim());
    }

    @Transactional
    public CustomerOrder customerConfirmReceived(Long orderId) {
        CustomerOrder order = getOrderOrThrow(orderId);
        order.setCustomerConfirmedReceived(true);
        if (!"COMPLETED".equalsIgnoreCase(order.getOrderStatus())) {
            order.setOrderStatus("COMPLETED");
        }
        if ("Cash".equalsIgnoreCase(order.getPaymentMethod()) && !"PAID".equalsIgnoreCase(order.getPaymentStatus())) {
            order.setPaymentStatus("PAID");
        }
        CustomerOrder saved = orderRepository.save(order);
        notifyOwnerOrderCompleted(saved, "Customer confirmed order received");
        return saved;
    }

    @Transactional
    public CustomerOrder saveFeedback(Long orderId, String feedbackText) {
        CustomerOrder order = getOrderOrThrow(orderId);
        if (feedbackText == null || feedbackText.isBlank()) {
            throw new IllegalArgumentException("feedbackText is required");
        }
        order.setFeedbackText(feedbackText.trim());
        return orderRepository.save(order);
    }

    private CustomerOrder getOrderOrThrow(Long orderId) {
        if (orderId == null) throw new IllegalArgumentException("orderId is required");
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));
    }

    private String normalizePaymentMethod(String paymentMethod) {
        if (paymentMethod == null) return "Cash";
        String pm = paymentMethod.trim();
        if (pm.equalsIgnoreCase("Mpesa") || pm.equalsIgnoreCase("M-Pesa") || pm.equalsIgnoreCase("M-PESA")) {
            return "Mpesa";
        }
        return "Cash";
    }

    private String normalizeDeliveryType(String deliveryType) {
        if (deliveryType == null) return "DELIVERY";
        String dt = deliveryType.trim().toUpperCase();
        if (dt.equalsIgnoreCase("PICKUP")) return "PICKUP";
        return "DELIVERY";
    }

    private void notifyOwnerOrderCompleted(CustomerOrder order, String action) {
        SubshopMessage msg = new SubshopMessage();
        msg.setBusinessId(order.getBusinessId());
        msg.setEmployeeId(0L);
        msg.setSenderName(order.getCustomerName() == null ? "Customer" : order.getCustomerName());
        msg.setSenderRole("CUSTOMER");
        msg.setMessageType("ORDER");
        msg.setMessageText(action + " (Order #" + order.getId() + ")");
        msg.setReadByOwner(false);
        msg.setReadByEmployee(true);
        messageRepository.save(msg);
    }
}

