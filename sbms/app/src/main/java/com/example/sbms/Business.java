package com.example.sbms;

import com.google.gson.annotations.SerializedName;

public class Business {

    @SerializedName("id")
    private Long id;

    @SerializedName("businessName")
    private String businessName;

    @SerializedName("ownerName")
    private String ownerName;

    @SerializedName("email")
    private String email;

    @SerializedName("phone")
    private String phone;

    @SerializedName("businessCategory")
    private String businessCategory;

    @SerializedName("location")
    private String location;

    @SerializedName("passwordHash")
    private String passwordHash;

    @SerializedName("accessToken")
    private String accessToken;

    // Empty constructor
    public Business() {}

    // Getters & Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getBusinessName() { return businessName; }
    public void setBusinessName(String businessName) { this.businessName = businessName; }

    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getBusinessCategory() { return businessCategory; }
    public void setBusinessCategory(String businessCategory) { this.businessCategory = businessCategory; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getAccessToken() { return accessToken; }
    public void setAccessToken(String accessToken) { this.accessToken = accessToken; }
}
