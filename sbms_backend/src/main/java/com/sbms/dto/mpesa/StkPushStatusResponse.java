package com.sbms.dto.mpesa;

public class StkPushStatusResponse {
    private String status;
    private Integer resultCode;
    private String resultDesc;
    private String receipt;
    private Integer amount;
    private String phone;

    // Getters and Setters
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getResultCode() { return resultCode; }
    public void setResultCode(Integer resultCode) { this.resultCode = resultCode; }

    public String getResultDesc() { return resultDesc; }
    public void setResultDesc(String resultDesc) { this.resultDesc = resultDesc; }

    public String getReceipt() { return receipt; }
    public void setReceipt(String receipt) { this.receipt = receipt; }

    public Integer getAmount() { return amount; }
    public void setAmount(Integer amount) { this.amount = amount; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
}