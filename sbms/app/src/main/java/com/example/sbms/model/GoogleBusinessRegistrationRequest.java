package com.example.sbms.model;

public class GoogleBusinessRegistrationRequest {
    private final String idToken;
    private final String businessName;
    private final String phone;
    private final String businessCategory;
    private final String location;

    public GoogleBusinessRegistrationRequest(String idToken, String businessName, String phone,
                                             String businessCategory, String location) {
        this.idToken = idToken;
        this.businessName = businessName;
        this.phone = phone;
        this.businessCategory = businessCategory;
        this.location = location;
    }
}
