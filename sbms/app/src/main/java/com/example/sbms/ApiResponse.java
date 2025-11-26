package com.example.sbms;

import com.example.sbms.Business;
import com.google.gson.annotations.SerializedName;

public class ApiResponse {

    @SerializedName("success")
    private boolean success;

    @SerializedName("message")
    private String message;

    @SerializedName("data")
    private Business data; // This will hold the registered or logged-in business

    // Optional: ID returned from backend (if any)
    @SerializedName("generatedId")
    private Long generatedId;

    public ApiResponse() { }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Business getData() {
        return data;
    }

    public void setData(Business data) {
        this.data = data;
    }

    public Long getGeneratedId() {
        return generatedId;
    }

    public void setGeneratedId(Long generatedId) {
        this.generatedId = generatedId;
    }
}
