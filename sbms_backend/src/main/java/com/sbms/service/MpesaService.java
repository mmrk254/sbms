package com.sbms.service;

import com.sbms.dto.mpesa.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Service
public class MpesaService {

    @Value("${mpesa.consumer.key}")
    private String consumerKey;

    @Value("${mpesa.consumer.secret}")
    private String consumerSecret;

    @Value("${mpesa.shortcode}")
    private String shortCode;

    @Value("${mpesa.passkey}")
    private String passKey;

    @Value("${mpesa.callback.url}")
    private String callbackUrl;

    @Value("${mpesa.api.url:https://sandbox.safaricom.co.ke}")
    private String mpesaApiUrl;

    // Add timeout to OkHttpClient
    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    // In-memory storage for STK push status
    private final Map<String, StkPushStatusResponse> stkStatusMap = new ConcurrentHashMap<>();

    /**
     * Get OAuth access token from M-Pesa
     */
    private String getAccessToken() throws IOException {
        System.out.println("=== Getting M-Pesa Access Token ===");
        System.out.println("API URL: " + mpesaApiUrl);
        System.out.println("Consumer Key: " + consumerKey.substring(0, 10) + "...");

        String auth = consumerKey + ":" + consumerSecret;
        String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes(StandardCharsets.UTF_8));

        Request request = new Request.Builder()
                .url(mpesaApiUrl + "/oauth/v1/generate?grant_type=client_credentials")
                .addHeader("Authorization", "Basic " + encodedAuth)
                .addHeader("Cache-Control", "no-cache")
                .get()
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            String responseBody = response.body() != null ? response.body().string() : "No body";
            System.out.println("Access Token Response Code: " + response.code());
            System.out.println("Access Token Response: " + responseBody);

            if (!response.isSuccessful()) {
                throw new IOException("Failed to get access token: " + response.code() + " - " + responseBody);
            }

            Map<String, Object> jsonResponse = objectMapper.readValue(responseBody, Map.class);
            String accessToken = (String) jsonResponse.get("access_token");

            if (accessToken == null || accessToken.isEmpty()) {
                throw new IOException("Access token is null or empty");
            }

            System.out.println("✓ Access token obtained successfully");
            return accessToken;
        }
    }

    /**
     * Generate password for STK push
     */
    private String generatePassword(String timestamp) {
        String rawPassword = shortCode + passKey + timestamp;
        return Base64.getEncoder().encodeToString(rawPassword.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Get current timestamp in M-Pesa format
     */
    private String getTimestamp() {
        return new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());
    }

    /**
     * Initiate STK Push
     */
    public StkPushInitResponse initiateStkPush(StkPushRequest request) throws IOException {
        System.out.println("\n=== Initiating STK Push ===");
        System.out.println("Business ID: " + request.getBusinessId());
        System.out.println("Amount: " + request.getAmount());
        System.out.println("Phone: " + request.getPhone());
        System.out.println("Account Ref: " + request.getAccountRef());

        // Validate phone number format
        String phone = request.getPhone();
        if (!phone.matches("^254\\d{9}$")) {
            System.err.println("✗ Invalid phone format: " + phone);
            throw new IllegalArgumentException("Phone number must be in format 254XXXXXXXXX");
        }

        // Check if using test phone
        if ("254708374149".equals(phone)) {
            System.out.println("✓ Using test phone number (will auto-approve)");
        } else {
            System.out.println("⚠ WARNING: Not using test phone! Real phones don't work in sandbox.");
            System.out.println("⚠ Use 254708374149 for testing!");
        }

        String accessToken = getAccessToken();
        String timestamp = getTimestamp();
        String password = generatePassword(timestamp);

        System.out.println("Timestamp: " + timestamp);
        System.out.println("Shortcode: " + shortCode);
        System.out.println("Callback URL: " + callbackUrl);

        // Build STK Push request
        Map<String, Object> stkRequest = new HashMap<>();
        stkRequest.put("BusinessShortCode", shortCode);
        stkRequest.put("Password", password);
        stkRequest.put("Timestamp", timestamp);
        stkRequest.put("TransactionType", "CustomerPayBillOnline");
        stkRequest.put("Amount", request.getAmount());
        stkRequest.put("PartyA", phone);
        stkRequest.put("PartyB", shortCode);
        stkRequest.put("PhoneNumber", phone);
        stkRequest.put("CallBackURL", callbackUrl);
        stkRequest.put("AccountReference", request.getAccountRef() != null ? request.getAccountRef() : "SBMS");
        stkRequest.put("TransactionDesc", request.getDescription() != null ? request.getDescription() : "Payment");

        String jsonBody = objectMapper.writeValueAsString(stkRequest);
        System.out.println("\nSTK Push Request Body:");
        System.out.println(jsonBody);

        Request httpRequest = new Request.Builder()
                .url(mpesaApiUrl + "/mpesa/stkpush/v1/processrequest")
                .addHeader("Authorization", "Bearer " + accessToken)
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(jsonBody, MediaType.parse("application/json")))
                .build();

        try (Response response = httpClient.newCall(httpRequest).execute()) {
            String responseBody = response.body().string();
            System.out.println("\n=== M-Pesa STK Response ===");
            System.out.println("Status Code: " + response.code());
            System.out.println("Response Body: " + responseBody);

            Map<String, Object> jsonResponse = objectMapper.readValue(responseBody, Map.class);
            StkPushInitResponse initResponse = new StkPushInitResponse();

            String responseCode = jsonResponse.get("ResponseCode") != null ?
                    jsonResponse.get("ResponseCode").toString() : null;

            initResponse.setCheckoutRequestId((String) jsonResponse.get("CheckoutRequestID"));
            initResponse.setMerchantRequestId((String) jsonResponse.get("MerchantRequestID"));
            initResponse.setResponseCode(responseCode);
            initResponse.setResponseDescription((String) jsonResponse.get("ResponseDescription"));
            initResponse.setCustomerMessage((String) jsonResponse.get("CustomerMessage"));

            System.out.println("Response Code: " + responseCode);
            System.out.println("CheckoutRequestID: " + initResponse.getCheckoutRequestId());

            if ("0".equals(responseCode)) {
                initResponse.setStatus("Requested");
                System.out.println("✓ STK Push initiated successfully!");

                // Initialize status as pending
                StkPushStatusResponse statusResponse = new StkPushStatusResponse();
                statusResponse.setStatus("Pending");
                statusResponse.setResultDesc("Payment request sent to customer");
                statusResponse.setResultCode(-1);
                stkStatusMap.put(initResponse.getCheckoutRequestId(), statusResponse);

            } else {
                initResponse.setStatus("Failed");
                String errorMsg = jsonResponse.get("errorMessage") != null ?
                        (String) jsonResponse.get("errorMessage") :
                        initResponse.getResponseDescription();
                initResponse.setErrorMessage(errorMsg);
                System.err.println("✗ STK Push failed: " + errorMsg);
            }

            return initResponse;
        }
    }

    /**
     * Query STK Push status
     */
    public StkPushStatusResponse queryStkStatus(String checkoutRequestId) throws IOException {
        System.out.println("\n=== Querying STK Status ===");
        System.out.println("CheckoutRequestID: " + checkoutRequestId);

        // Check cache first
        if (stkStatusMap.containsKey(checkoutRequestId)) {
            StkPushStatusResponse cachedStatus = stkStatusMap.get(checkoutRequestId);
            System.out.println("Cached Status: " + cachedStatus.getStatus());

            if ("Success".equals(cachedStatus.getStatus()) || "Failed".equals(cachedStatus.getStatus())) {
                System.out.println("✓ Returning final cached status");
                return cachedStatus;
            }
        }

        String accessToken = getAccessToken();
        String timestamp = getTimestamp();
        String password = generatePassword(timestamp);

        Map<String, Object> queryRequest = new HashMap<>();
        queryRequest.put("BusinessShortCode", shortCode);
        queryRequest.put("Password", password);
        queryRequest.put("Timestamp", timestamp);
        queryRequest.put("CheckoutRequestID", checkoutRequestId);

        String jsonBody = objectMapper.writeValueAsString(queryRequest);
        System.out.println("Query Request: " + jsonBody);

        Request httpRequest = new Request.Builder()
                .url(mpesaApiUrl + "/mpesa/stkpushquery/v1/query")
                .addHeader("Authorization", "Bearer " + accessToken)
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(jsonBody, MediaType.parse("application/json")))
                .build();

        try (Response response = httpClient.newCall(httpRequest).execute()) {
            String responseBody = response.body().string();
            System.out.println("\n=== Status Query Response ===");
            System.out.println("Status Code: " + response.code());
            System.out.println("Response Body: " + responseBody);

            Map<String, Object> jsonResponse = objectMapper.readValue(responseBody, Map.class);
            StkPushStatusResponse statusResponse = new StkPushStatusResponse();

            Object resultCodeObj = jsonResponse.get("ResultCode");
            Integer resultCode = resultCodeObj != null ?
                    Integer.parseInt(resultCodeObj.toString()) : -1;

            statusResponse.setResultCode(resultCode);
            statusResponse.setResultDesc((String) jsonResponse.get("ResultDesc"));

            System.out.println("Result Code: " + resultCode);
            System.out.println("Result Desc: " + statusResponse.getResultDesc());

            if (resultCode == 0) {
                statusResponse.setStatus("Success");
                statusResponse.setResultDesc("Payment completed successfully");
                System.out.println("✓ Payment SUCCESS!");

            } else if (resultCode == 1032) {
                statusResponse.setStatus("Failed");
                statusResponse.setResultDesc("Request cancelled by user");
                System.out.println("✗ Payment CANCELLED by user");

            } else if (resultCode == 1037) {
                statusResponse.setStatus("Failed");
                statusResponse.setResultDesc("Timeout - Customer did not respond");
                System.out.println("✗ Payment TIMEOUT");

            } else if (resultCode == 1) {
                statusResponse.setStatus("Failed");
                statusResponse.setResultDesc("Insufficient balance");
                System.out.println("✗ INSUFFICIENT BALANCE");

            } else if (resultCode > 0) {
                statusResponse.setStatus("Failed");
                System.out.println("✗ Payment FAILED with code: " + resultCode);

            } else {
                statusResponse.setStatus("Pending");
                statusResponse.setResultDesc("Payment request pending");
                System.out.println("⏳ Still PENDING...");
            }

            // Cache the result
            stkStatusMap.put(checkoutRequestId, statusResponse);
            return statusResponse;
        }
    }

    /**
     * Process M-Pesa callback
     */
    public void processCallback(Map<String, Object> callbackData) {
        try {
            System.out.println("\n=== Processing M-Pesa Callback ===");
            System.out.println("Callback Data: " + objectMapper.writeValueAsString(callbackData));

            Map<String, Object> body = (Map<String, Object>) callbackData.get("Body");
            Map<String, Object> stkCallback = (Map<String, Object>) body.get("stkCallback");

            String checkoutRequestId = (String) stkCallback.get("CheckoutRequestID");
            Integer resultCode = (Integer) stkCallback.get("ResultCode");
            String resultDesc = (String) stkCallback.get("ResultDesc");

            System.out.println("CheckoutRequestID: " + checkoutRequestId);
            System.out.println("ResultCode: " + resultCode);
            System.out.println("ResultDesc: " + resultDesc);

            StkPushStatusResponse statusResponse = new StkPushStatusResponse();
            statusResponse.setResultCode(resultCode);
            statusResponse.setResultDesc(resultDesc);

            if (resultCode == 0) {
                statusResponse.setStatus("Success");
                System.out.println("✓ Callback: Payment SUCCESS");
            } else {
                statusResponse.setStatus("Failed");
                System.out.println("✗ Callback: Payment FAILED");
            }

            // Update cache
            stkStatusMap.put(checkoutRequestId, statusResponse);
            System.out.println("✓ Status updated in cache");

        } catch (Exception e) {
            System.err.println("✗ Error processing callback: " + e.getMessage());
            e.printStackTrace();
        }
    }
}