package com.example.sbms.model;

public class SubshopMessage {
    private Long id;
    private Long businessId;
    private Long employeeId;
    private String senderName;
    private String senderRole;
    private String messageText;
    private String messageType;
    private String mediaUrl;
    private boolean readByOwner;
    private boolean readByEmployee;
    private String createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }
    public String getSenderRole() { return senderRole; }
    public void setSenderRole(String senderRole) { this.senderRole = senderRole; }
    public String getMessageText() { return messageText; }
    public void setMessageText(String messageText) { this.messageText = messageText; }
    public String getMessageType() { return messageType; }
    public void setMessageType(String messageType) { this.messageType = messageType; }
    public String getMediaUrl() { return mediaUrl; }
    public void setMediaUrl(String mediaUrl) { this.mediaUrl = mediaUrl; }
    public boolean isReadByOwner() { return readByOwner; }
    public void setReadByOwner(boolean readByOwner) { this.readByOwner = readByOwner; }
    public boolean isReadByEmployee() { return readByEmployee; }
    public void setReadByEmployee(boolean readByEmployee) { this.readByEmployee = readByEmployee; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
