package com.sbms.service;

import com.sbms.dto.mpesa.StkPushRequest;
import com.sbms.dto.mpesa.StkPushInitResponse;
import com.sbms.dto.mpesa.StkPushStatusResponse;
import com.sbms.dto.CustomerOrderPaymentPaidRequestDto;
import com.sbms.dto.SaleRequestDto;
import com.sbms.entity.CustomerOrder;
import com.sbms.entity.Payment;
import com.sbms.repository.PaymentRepository;
import com.sbms.repository.SaleRepository;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import okhttp3.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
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
    private String shortcode;

    @Value("${mpesa.passkey}")
    private String passkey;

    @Value("${mpesa.callback.base-url}")
    private String callbackBaseUrl;

    // ✅ Auto-record payments when callback succeeds
    @Autowired
    private PaymentRepository paymentRepository;
    @Autowired
    private CustomerOrderService customerOrderService;
    @Autowired
    private SaleService saleService;
    @Autowired
    private SaleRepository saleRepository;

    // checkoutRequestId → status
    private final ConcurrentHashMap<String, StkPushStatusResponse> statusStore
            = new ConcurrentHashMap<>();

    // ✅ Store context so we can record Payment on callback
    private final ConcurrentHashMap<String, Long>    businessIdStore      = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String>  phoneStore           = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Double>  amountStore          = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long>    orderIdStore         = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Boolean> paymentRecordedStore = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Boolean> orderMarkedPaidStore = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long>    productIdStore       = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Integer> quantityStore        = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String>  customerNameStore    = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String>  categoryStore        = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long>    employeeIdStore      = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long>    orderBusinessIdStore = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Boolean> saleRecordedStore    = new ConcurrentHashMap<>();

    private static final String SANDBOX_BASE = "https://sandbox.safaricom.co.ke";

    // ✅ Increased timeouts — 30s was too short for the sandbox + ngrok chain
    private final OkHttpClient http = new OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(90, TimeUnit.SECONDS)
            .build();

    private final ObjectMapper mapper = new ObjectMapper();

    // ─────────────────────────────────────────────────────────────
    //  1. Get access token
    // ─────────────────────────────────────────────────────────────
    public String getAccessToken() throws IOException {
        String credentials = Base64.getEncoder()
                .encodeToString((consumerKey + ":" + consumerSecret).getBytes());

        Request request = new Request.Builder()
                .url(SANDBOX_BASE + "/oauth/v1/generate?grant_type=client_credentials")
                .addHeader("Authorization", "Basic " + credentials)
                .get()
                .build();

        try (Response response = http.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null)
                throw new IOException("Failed to get access token: HTTP " + response.code());
            JsonNode json = mapper.readTree(response.body().string());
            return json.get("access_token").asText();
        }
    }

    // ─────────────────────────────────────────────────────────────
    //  2. Generate password / timestamp
    // ─────────────────────────────────────────────────────────────
    public String generatePassword(String timestamp) {
        return Base64.getEncoder()
                .encodeToString((shortcode + passkey + timestamp).getBytes());
    }

    public String generateTimestamp() {
        return LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
    }

    // ─────────────────────────────────────────────────────────────
    //  3. Initiate STK Push
    // ─────────────────────────────────────────────────────────────
    public StkPushInitResponse initiateStkPush(StkPushRequest req) throws IOException {
        String token     = getAccessToken();
        String timestamp = generateTimestamp();
        String password  = generatePassword(timestamp);
        String phone     = normalisePhone(req.getPhone());
        String callbackUrl = callbackBaseUrl + "/payments/mpesa/callback";

        // M-Pesa requires Amount as integer
        int amountInt = (int) Math.ceil(req.getAmount());

        String payload = "{"
                + "\"BusinessShortCode\": \"" + shortcode + "\","
                + "\"Password\": \"" + password + "\","
                + "\"Timestamp\": \"" + timestamp + "\","
                + "\"TransactionType\": \"CustomerPayBillOnline\","
                + "\"Amount\": " + amountInt + ","
                + "\"PartyA\": \"" + phone + "\","
                + "\"PartyB\": \"" + shortcode + "\","
                + "\"PhoneNumber\": \"" + phone + "\","
                + "\"CallBackURL\": \"" + callbackUrl + "\","
                + "\"AccountReference\": \"" + req.getAccountRef() + "\","
                + "\"TransactionDesc\": \"" + req.getDescription() + "\""
                + "}";

        RequestBody body = RequestBody.create(payload, MediaType.get("application/json"));
        Request request = new Request.Builder()
                .url(SANDBOX_BASE + "/mpesa/stkpush/v1/processrequest")
                .addHeader("Authorization", "Bearer " + token)
                .post(body)
                .build();

        try (Response response = http.newCall(request).execute()) {
            String responseBody = response.body() != null ? response.body().string() : "{}";
            JsonNode json = mapper.readTree(responseBody);
            StkPushInitResponse result = new StkPushInitResponse();

            if (response.isSuccessful() && json.has("CheckoutRequestID")) {
                String checkoutId = json.get("CheckoutRequestID").asText();
                result.setCheckoutRequestId(checkoutId);
                result.setMerchantRequestId(json.get("MerchantRequestID").asText());
                result.setResponseCode(json.get("ResponseCode").asText());
                result.setResponseDescription(json.get("ResponseDescription").asText());
                result.setCustomerMessage(json.get("CustomerMessage").asText());
                result.setStatus("PENDING");

                // Pre-seed PENDING in store
                StkPushStatusResponse pending = new StkPushStatusResponse();
                pending.setStatus("PENDING");
                pending.setResultCode("-1");
                pending.setResultDesc("Waiting for customer to enter PIN");
                statusStore.put(checkoutId, pending);

                // ✅ Store context for payment recording
                if (req.getBusinessId() != null) businessIdStore.put(checkoutId, req.getBusinessId());
                phoneStore.put(checkoutId, phone);
                amountStore.put(checkoutId, req.getAmount());
                if (req.getOrderId() != null && req.getOrderId() > 0) {
                    orderIdStore.put(checkoutId, req.getOrderId());
                    orderBusinessIdStore.put(checkoutId, req.getBusinessId());
                }
                if (req.getProductId() != null) productIdStore.put(checkoutId, req.getProductId());
                if (req.getQuantity() != null) quantityStore.put(checkoutId, req.getQuantity());
                if (req.getCustomerName() != null) customerNameStore.put(checkoutId, req.getCustomerName());
                if (req.getCategory() != null) categoryStore.put(checkoutId, req.getCategory());
                if (req.getEmployeeId() != null) employeeIdStore.put(checkoutId, req.getEmployeeId());

            } else {
                result.setStatus("FAILED");
                result.setErrorMessage(json.has("errorMessage")
                        ? json.get("errorMessage").asText()
                        : "STK push failed: " + responseBody);
            }
            return result;
        }
    }

    // ─────────────────────────────────────────────────────────────
    //  4. Query STK status (polling fallback)
    // ─────────────────────────────────────────────────────────────
    public StkPushStatusResponse queryStkStatus(String checkoutRequestId) throws IOException {
        StkPushStatusResponse cached = statusStore.get(checkoutRequestId);
        if (cached != null && !"PENDING".equals(cached.getStatus())) return cached;
        if (cached == null) throw new IllegalArgumentException("Checkout request not found");

        String token     = getAccessToken();
        String timestamp = generateTimestamp();
        String password  = generatePassword(timestamp);

        String payload = "{"
                + "\"BusinessShortCode\": \"" + shortcode + "\","
                + "\"Password\": \"" + password + "\","
                + "\"Timestamp\": \"" + timestamp + "\","
                + "\"CheckoutRequestID\": \"" + checkoutRequestId + "\""
                + "}";

        RequestBody body = RequestBody.create(payload, MediaType.get("application/json"));
        Request request = new Request.Builder()
                .url(SANDBOX_BASE + "/mpesa/stkpushquery/v1/query")
                .addHeader("Authorization", "Bearer " + token)
                .post(body)
                .build();

        try (Response response = http.newCall(request).execute()) {
            String responseBody = response.body() != null ? response.body().string() : "{}";
            JsonNode json = mapper.readTree(responseBody);
            StkPushStatusResponse result = new StkPushStatusResponse();

            if (response.isSuccessful() && json.has("ResultCode")) {
                String resultCode = json.get("ResultCode").asText();
                result.setResultCode(resultCode);
                result.setResultDesc(json.has("ResultDesc") ? json.get("ResultDesc").asText() : "");

                switch (resultCode) {
                    case "0":
                        result.setStatus("SUCCESS");
                        if (json.has("CallbackMetadata"))
                            extractCallbackMetadata(json.get("CallbackMetadata"), result);
                        recordPaymentIfNeeded(checkoutRequestId, result);
                        markOrderPaidIfNeeded(checkoutRequestId, result);
                        recordSaleIfNeeded(checkoutRequestId, result);
                        break;
                    case "1032": result.setStatus("CANCELLED");           break;
                    case "1037": result.setStatus("TIMEOUT");             break;
                    case "1":    result.setStatus("INSUFFICIENT_BALANCE");break;
                    default:     result.setStatus("PENDING");             break;
                }
                statusStore.put(checkoutRequestId, result);
            } else {
                if (cached != null) return cached;
                result.setStatus("PENDING");
                result.setResultDesc("Status not available yet");
            }
            return result;
        }
    }

    public boolean checkoutBelongsToBusiness(String checkoutRequestId, Long businessId) {
        return businessId != null && businessId.equals(businessIdStore.get(checkoutRequestId));
    }

    public boolean isOrderCheckout(String checkoutRequestId) {
        return orderIdStore.containsKey(checkoutRequestId);
    }

    // ─────────────────────────────────────────────────────────────
    //  5. Process callback from Safaricom
    // ─────────────────────────────────────────────────────────────
    public void processCallback(Map<String, Object> callbackData) throws IOException {
        processCallback((JsonNode) mapper.valueToTree(callbackData));
    }

    public void processCallback(JsonNode callbackData) {
        try {
            JsonNode body       = callbackData.path("Body").path("stkCallback");
            String checkoutId  = body.path("CheckoutRequestID").asText();
            String resultCode  = body.path("ResultCode").asText();
            String resultDesc  = body.path("ResultDesc").asText();

            StkPushStatusResponse status = new StkPushStatusResponse();
            status.setResultCode(resultCode);
            status.setResultDesc(resultDesc);

            if ("0".equals(resultCode)) {
                status.setStatus("SUCCESS");
                JsonNode metadata = body.path("CallbackMetadata");
                if (!metadata.isMissingNode()) extractCallbackMetadata(metadata, status);
                // ✅ Record the payment
                recordPaymentIfNeeded(checkoutId, status);
                markOrderPaidIfNeeded(checkoutId, status);
                recordSaleIfNeeded(checkoutId, status);
            } else if ("1032".equals(resultCode)) {
                status.setStatus("CANCELLED");
            } else if ("1037".equals(resultCode)) {
                status.setStatus("TIMEOUT");
            } else if ("1".equals(resultCode)) {
                status.setStatus("INSUFFICIENT_BALANCE");
            } else {
                status.setStatus("FAILED");
            }

            statusStore.put(checkoutId, status);
        } catch (Exception e) {
            System.err.println("MpesaService.processCallback error: " + e.getMessage());
        }
    }

    // ─────────────────────────────────────────────────────────────
    //  Record Payment in DB (idempotent — runs exactly once per checkout)
    // ─────────────────────────────────────────────────────────────
    private void recordPaymentIfNeeded(String checkoutId, StkPushStatusResponse status) {
        // Guard: only record once
        if (paymentRecordedStore.putIfAbsent(checkoutId, true) != null) return;

        try {
            Long businessId = businessIdStore.get(checkoutId);
            if (businessId == null) {
                System.err.println("MpesaService: no businessId for checkoutId=" + checkoutId);
                return;
            }

            Double amount = status.getAmount();
            if (amount == null || amount <= 0) {
                amount = amountStore.get(checkoutId);
            }
            if (amount == null || amount <= 0) {
                System.err.println("MpesaService: invalid amount for checkoutId=" + checkoutId);
                return;
            }

            // Prefer actual phone from callback metadata as customer name
            String customerName = (status.getPhone() != null && !status.getPhone().isEmpty())
                    ? status.getPhone()
                    : phoneStore.getOrDefault(checkoutId, "M-Pesa Customer");

            Payment payment = new Payment();
            payment.setBusinessId(businessId);
            payment.setCustomerName(customerName);
            payment.setAmount(BigDecimal.valueOf(amount));
            payment.setPaymentMethod("Mpesa");
            String reference = (status.getReceipt() != null && !status.getReceipt().isBlank())
                    ? status.getReceipt()
                    : checkoutId;
            if (paymentRepository.findByBusinessIdAndReferenceNumber(businessId, reference).isPresent()) {
                return;
            }
            payment.setReferenceNumber(reference);
            payment.setPaymentDate(LocalDateTime.now());

            paymentRepository.save(payment);
            System.out.println("✅ Payment recorded — businessId=" + businessId
                    + " amount=" + amount
                    + " receipt=" + status.getReceipt());

        } catch (Exception e) {
            System.err.println("MpesaService.recordPaymentIfNeeded error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void markOrderPaidIfNeeded(String checkoutId, StkPushStatusResponse status) {
        if (orderMarkedPaidStore.putIfAbsent(checkoutId, true) != null) return;
        try {
            Long orderId = orderIdStore.get(checkoutId);
            if (orderId == null || orderId <= 0) return;
            Long expectedBusinessId = orderBusinessIdStore.get(checkoutId);
            CustomerOrder order = customerOrderService.findOrderById(orderId).orElse(null);
            if (order == null || expectedBusinessId == null || !expectedBusinessId.equals(order.getBusinessId())) return;
            if (!"Mpesa".equalsIgnoreCase(order.getPaymentMethod())
                    || !"PENDING".equalsIgnoreCase(order.getPaymentStatus())) return;
            Double expectedAmount = amountStore.get(checkoutId);
            if (expectedAmount == null || Math.ceil(order.getTotalAmountKes().doubleValue()) != Math.ceil(expectedAmount)) return;
            String receipt = (status.getReceipt() != null && !status.getReceipt().isBlank())
                    ? status.getReceipt()
                    : checkoutId;
            CustomerOrderPaymentPaidRequestDto req = new CustomerOrderPaymentPaidRequestDto();
            req.setReferenceNumber(receipt);
            customerOrderService.markMpesaPaid(orderId, req);
        } catch (Exception e) {
            System.err.println("MpesaService.markOrderPaidIfNeeded error: " + e.getMessage());
        }
    }

    private void recordSaleIfNeeded(String checkoutId, StkPushStatusResponse status) {
        if (saleRecordedStore.putIfAbsent(checkoutId, true) != null) return;
        try {
            Long businessId = businessIdStore.get(checkoutId);
            Long productId = productIdStore.get(checkoutId);
            Integer qty = quantityStore.get(checkoutId);
            if (businessId == null || productId == null || qty == null || qty <= 0) return;
            String reference = (status.getReceipt() != null && !status.getReceipt().isBlank()) ? status.getReceipt() : checkoutId;
            if (saleRepository.findByBusinessIdAndReferenceNumber(businessId, reference).isPresent()) return;

            Double amount = status.getAmount();
            if (amount == null || amount <= 0) amount = amountStore.get(checkoutId);
            if (amount == null || amount <= 0) return;

            SaleRequestDto req = new SaleRequestDto();
            req.setBusinessId(businessId);
            req.setProductId(productId);
            req.setEmployeeId(employeeIdStore.get(checkoutId));
            req.setCustomerName(customerNameStore.getOrDefault(checkoutId, phoneStore.getOrDefault(checkoutId, "M-Pesa Customer")));
            req.setPaymentMethod("Mpesa");
            req.setReferenceNumber(reference);
            req.setQuantity(qty);
            req.setAmountPaidKes(amount);
            req.setCategory(categoryStore.getOrDefault(checkoutId, "General"));
            req.setReceiptUriString(null);
            saleService.addSale(req);
        } catch (Exception e) {
            System.err.println("MpesaService.recordSaleIfNeeded error: " + e.getMessage());
        }
    }

    // ─────────────────────────────────────────────────────────────
    //  Helpers
    // ─────────────────────────────────────────────────────────────
    private void extractCallbackMetadata(JsonNode metadata, StkPushStatusResponse result) {
        try {
            JsonNode items = metadata.path("Item");
            if (items.isArray()) {
                for (JsonNode item : items) {
                    String name = item.path("Name").asText();
                    switch (name) {
                        case "Amount":
                            result.setAmount(item.path("Value").asDouble());
                            break;
                        case "MpesaReceiptNumber":
                            result.setReceipt(item.path("Value").asText());
                            break;
                        case "PhoneNumber":
                            result.setPhone(item.path("Value").asText());
                            break;
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("extractCallbackMetadata error: " + e.getMessage());
        }
    }

    private String normalisePhone(String phone) {
        if (phone == null) return "";
        phone = phone.trim().replaceAll("\\s+", "").replaceAll("-", "");
        if (phone.startsWith("+254")) return phone.substring(1);
        if (phone.startsWith("0"))    return "254" + phone.substring(1);
        if (phone.startsWith("254"))  return phone;
        return "254" + phone;
    }
}
