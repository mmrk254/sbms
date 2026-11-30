package com.sbms.dto;

public class GoogleBusinessRegistrationRequest {
    private String idToken;
    private String businessName;
    private String phone;
    private String businessCategory;
    private String location;

    public String getIdToken() { return idToken; }
    public void setIdToken(String idToken) { this.idToken = idToken; }
    public String getBusinessName() { return businessName; }
    public void setBusinessName(String businessName) { this.businessName = businessName; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getBusinessCategory() { return businessCategory; }
    public void setBusinessCategory(String businessCategory) { this.businessCategory = businessCategory; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
}
