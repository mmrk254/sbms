package com.sbms.dto.mpesa;

public class StkPushRequest {

    private Long businessId;   // ← ADDED: MpesaController calls getBusinessId()
    private String phone;
    private double amount;
    private String accountRef;
    private String description;
    private Long orderId;
    private Long productId;
    private Integer quantity;
    private String customerName;
    private String category;
    private Long employeeId;

    public StkPushRequest() {}

    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }

    public String getAccountRef() { return accountRef; }
    public void setAccountRef(String accountRef) { this.accountRef = accountRef; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
}