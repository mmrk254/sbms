package com.example.sbms.model;

import com.google.gson.annotations.SerializedName;

public class Employee {
    @SerializedName("id")
    private Long id;

    @SerializedName("businessId")
    private Long businessId;

    @SerializedName("fullName")
    private String fullName;

    @SerializedName("email")
    private String email;

    @SerializedName("phone")
    private String phone;

    @SerializedName("position")
    private String position;

    @SerializedName("salary")
    private String salary;

    @SerializedName("dateHired")
    private String dateHired;

    @SerializedName("status")
    private String status;

    // Constructors
    public Employee() {}

    public Employee(Long id, Long businessId, String fullName, String email, String phone,
                    String position, String salary, String dateHired, String status) {
        this.id = id;
        this.businessId = businessId;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.position = position;
        this.salary = salary;
        this.dateHired = dateHired;
        this.status = status;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getPosition() { return position; }
    public void setPosition(String position) { this.position = position; }

    public String getSalary() { return salary; }
    public void setSalary(String salary) { this.salary = salary; }

    public String getDateHired() { return dateHired; }
    public void setDateHired(String dateHired) { this.dateHired = dateHired; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}