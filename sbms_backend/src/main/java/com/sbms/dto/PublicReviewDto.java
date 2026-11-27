package com.sbms.dto;

public class PublicReviewDto {
    private final String customerName = "Customer";
    private final String feedbackText;

    public PublicReviewDto(String feedbackText) {
        this.feedbackText = feedbackText;
    }

    public String getCustomerName() { return customerName; }
    public String getFeedbackText() { return feedbackText; }
}
