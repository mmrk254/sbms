package com.sbms.dto.mpesa;

public class StkPushRequest {
    private Long businessId;
    private int amount;
    private String phone;
    private String accountRef;
    private String description;

    // Getters and Setters
    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }

    public int getAmount() { return amount; }
    public void setAmount(int amount) { this.amount = amount; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getAccountRef() { return accountRef; }
    public void setAccountRef(String accountRef) { this.accountRef = accountRef; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}