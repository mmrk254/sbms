package com.example.sbms.api;

import com.example.sbms.Business;
import com.example.sbms.model.BusinessStats;
import com.example.sbms.model.Cashflow;
import com.example.sbms.model.Employee;
import com.example.sbms.model.Expense;
import com.example.sbms.model.Payment;
import com.example.sbms.model.Product;
import com.example.sbms.model.SaleRecord;
import com.example.sbms.model.SubshopMessage;
import com.example.sbms.model.CommissionWithdrawal;
import com.example.sbms.model.CustomerOrder;
import com.example.sbms.model.CustomerOrderCreateRequest;
import com.example.sbms.model.CustomerOrderPaymentPaidRequest;
import com.example.sbms.model.CustomerOrderShippingStatusRequest;
import com.example.sbms.model.SubshopAccountLoginRequest;
import com.example.sbms.model.SubshopAccountLoginResponse;
import com.example.sbms.model.SubshopAccountItem;
import com.example.sbms.model.SubshopAccountRegisterRequest;
import java.util.Map;

import java.util.List;
// Map is used across multiple endpoints

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.http.*;

public interface ApiService {

    // ============================
    // ======== PRODUCTS ==========
    // ============================
    @GET("api/products/business/{businessId}")
    Call<List<Product>> getAllProducts(@Path("businessId") Long businessId);

    @GET("api/products/business/{businessId}/low-stock")
    Call<List<Product>> getLowStockProducts(@Path("businessId") Long businessId);

    @GET("api/products/business/{businessId}/categories")
    Call<List<String>> getCategories(@Path("businessId") Long businessId);

    @GET("api/products/business/{businessId}/category/{category}")
    Call<List<Product>> getProductsByCategory(@Path("businessId") Long businessId,
                                              @Path("category") String category);

    @GET("api/products/{id}/business/{businessId}")
    Call<Product> getProductById(@Path("id") Long id,
                                 @Path("businessId") Long businessId);

    @POST("api/products/business/{businessId}")
    Call<Product> createProduct(@Path("businessId") Long businessId,
                                @Body Product product);

    @PUT("api/products/{id}/business/{businessId}")
    Call<Product> updateProduct(@Path("id") Long id,
                                @Path("businessId") Long businessId,
                                @Body Product product);

    @DELETE("api/products/{id}/business/{businessId}")
    Call<Void> deleteProduct(@Path("id") Long id,
                             @Path("businessId") Long businessId);

    // ============================
    // ========= SALES ============
    // ============================
    @GET("api/sales/{businessId}")
    Call<List<SaleRecord>> getSalesForBusiness(@Path("businessId") Long businessId);

    @GET("api/sales/{businessId}")
    Call<List<SaleRecord>> getSalesForEmployee(@Path("businessId") Long businessId,
                                               @Query("employeeId") Long employeeId);

    @GET("api/sales/{businessId}/today")
    Call<List<SaleRecord>> getTodaySales(@Path("businessId") Long businessId);

    @GET("api/sales/{businessId}/today")
    Call<List<SaleRecord>> getTodaySalesForEmployee(@Path("businessId") Long businessId,
                                                     @Query("employeeId") Long employeeId);

    @POST("api/sales")
    Call<SaleRecord> recordSale(@Body SaleRecord saleRecord);

    @DELETE("api/sales/{id}")
    Call<Void> deleteSale(@Path("id") Long saleId);

    // ============================
    // ======== EMPLOYEES =========
    // ============================
    @GET("api/employees/business/{businessId}")
    Call<List<Employee>> getAllEmployees(@Path("businessId") Long businessId);

    @GET("api/employees/business/{businessId}/active")
    Call<List<Employee>> getActiveEmployees(@Path("businessId") Long businessId);

    @GET("api/employees/business/{businessId}/search")
    Call<List<Employee>> searchEmployees(@Path("businessId") Long businessId,
                                         @Query("query") String query);

    @GET("api/employees/{id}/business/{businessId}")
    Call<Employee> getEmployee(@Path("id") Long id,
                               @Path("businessId") Long businessId);

    @POST("api/employees/business/{businessId}")
    Call<Employee> createEmployee(@Path("businessId") Long businessId,
                                  @Body Map<String, Object> employeeData);

    @PUT("api/employees/{id}/business/{businessId}")
    Call<Employee> updateEmployee(@Path("id") Long id,
                                  @Path("businessId") Long businessId,
                                  @Body Map<String, Object> employeeData);

    @DELETE("api/employees/{id}/business/{businessId}")
    Call<Void> deleteEmployee(@Path("id") Long id,
                              @Path("businessId") Long businessId);

    @GET("api/employees/business/{businessId}/active-count")
    Call<Long> getActiveEmployeeCount(@Path("businessId") Long businessId);

    // ============================
    // ======== PAYMENTS ==========
    // ============================
    @GET("api/payments/business/{businessId}")
    Call<List<Payment>> getAllPayments(@Path("businessId") Long businessId);

    @GET("api/payments/{id}")
    Call<Payment> getPaymentById(@Path("id") Long id);

    @POST("api/payments/business/{businessId}")
    Call<Payment> createPayment(@Path("businessId") Long businessId,
                                @Body Payment payment);

    @PUT("api/payments/{id}")
    Call<Payment> updatePayment(@Path("id") Long id,
                                @Body Payment payment);

    @DELETE("api/payments/{id}")
    Call<Void> deletePayment(@Path("id") Long id);

    @GET("api/payments/business/{businessId}/total")
    Call<Map<String, Double>> getTotalPayments(@Path("businessId") Long businessId);

    // ============================
    // ======== EXPENSES ==========
    // ============================
    @GET("api/expenses/business/{businessId}")
    Call<List<Expense>> getAllExpenses(@Path("businessId") Long businessId);

    @GET("api/expenses/business/{businessId}/category/{category}")
    Call<List<Expense>> getExpensesByCategory(@Path("businessId") Long businessId,
                                              @Path("category") String category);

    @GET("api/expenses/business/{businessId}/categories")
    Call<List<String>> getExpenseCategories(@Path("businessId") Long businessId);

    @GET("api/expenses/{id}")
    Call<Expense> getExpenseById(@Path("id") Long id);

    @POST("api/expenses/business/{businessId}")
    Call<Expense> createExpense(@Path("businessId") Long businessId,
                                @Body Expense expense);

    @POST("api/expenses/business/{businessId}/auto-salary")
    Call<List<Expense>> createSalaryExpenses(@Path("businessId") Long businessId);

    @PUT("api/expenses/{id}")
    Call<Expense> updateExpense(@Path("id") Long id,
                                @Body Expense expense);

    @DELETE("api/expenses/{id}")
    Call<Void> deleteExpense(@Path("id") Long id);

    @GET("api/expenses/business/{businessId}/total")
    Call<Map<String, Double>> getTotalExpenses(@Path("businessId") Long businessId);

    @GET("api/expenses/business/{businessId}/salary-total")
    Call<Map<String, Double>> getTotalSalaryExpenses(@Path("businessId") Long businessId);

    // ============================
    // ======== CASHFLOW ==========
    // ============================
    @GET("api/cashflow/business/{businessId}/monthly")
    Call<Cashflow> getMonthlyCashflow(@Path("businessId") Long businessId);

    @GET("api/cashflow/business/{businessId}/all-time")
    Call<Cashflow> getAllTimeCashflow(@Path("businessId") Long businessId);

    // ============================
    // ======== BUSINESS ==========
    // ============================
    @POST("register")
    Call<Business> registerBusiness(@Body Business business);

    @FormUrlEncoded
    @POST("login")
    Call<Business> loginBusiness(@Field("email") String email,
                                 @Field("password") String password);

    @GET("api/auth/top-businesses")
    Call<List<BusinessStats>> getTopBusinesses(@Query("limit") int limit);

    @GET("api/auth/business/{id}")
    Call<Business> getBusinessById(@Path("id") Long id);

    @GET("api/auth/business/{id}/logo")
    Call<Map<String, String>> getBusinessLogo(@Path("id") Long id);

    @PUT("api/auth/business/{id}/logo")
    Call<Map<String, String>> saveBusinessLogo(@Path("id") Long id, @Body Map<String, String> body);

    @DELETE("api/auth/business/{id}/logo")
    Call<Void> deleteBusinessLogo(@Path("id") Long id);

    @PUT("api/auth/business/{id}/name")
    Call<Map<String, Object>> updateBusinessName(@Path("id") Long id,
                                                 @Body Map<String, String> request);

    @PUT("api/auth/business/{id}/category")
    Call<Map<String, Object>> updateBusinessCategory(@Path("id") Long id,
                                                     @Body Map<String, String> request);

    /** Used by SettingsActivity.saveBusinessInfo() — must return Map<String,String> */
    @PUT("api/auth/business/{id}/info")
    Call<Map<String, String>> updateBusinessInfo(@Path("id") Long id,
                                                 @Body Map<String, String> request);

    @DELETE("api/auth/business/{id}")
    Call<Map<String, String>> deleteBusinessAccount(@Path("id") Long id);

    /** Permanently delete a business account — used by SettingsActivity.deleteAccount() */
    @DELETE("api/auth/business/{id}")
    Call<Void> deleteBusiness(@Path("id") Long businessId);

    /** Body: { "currentPassword": "...", "newPassword": "..." } */
    @POST("api/auth/business/{id}/change-password")
    Call<Map<String, String>> changePassword(@Path("id") Long businessId,
                                             @Body Map<String, String> request);

    // ============================
    // ======== MESSAGES ==========
    // ============================
    @GET("api/messages/business/{businessId}")
    Call<List<SubshopMessage>> getBusinessMessages(@Path("businessId") Long businessId);

    @GET("api/messages/business/{businessId}/employee/{employeeId}")
    Call<List<SubshopMessage>> getEmployeeMessages(@Path("businessId") Long businessId,
                                                   @Path("employeeId") Long employeeId);

    @POST("api/messages")
    Call<SubshopMessage> sendSubshopMessage(@Body SubshopMessage message);

    @GET("api/messages/business/{businessId}/unread-count")
    Call<Map<String, Long>> getMessageUnreadCount(@Path("businessId") Long businessId);

    @GET("api/messages/business/{businessId}/employee/{employeeId}/unread-count")
    Call<Map<String, Long>> getEmployeeMessageUnreadCount(@Path("businessId") Long businessId,
                                                          @Path("employeeId") Long employeeId);

    @PUT("api/messages/{id}/read")
    Call<Map<String, String>> markMessageRead(@Path("id") Long messageId);

    @PUT("api/messages/business/{businessId}/read-all")
    Call<Map<String, String>> markAllMessagesRead(@Path("businessId") Long businessId);

    @PUT("api/messages/business/{businessId}/employee/{employeeId}/read-all")
    Call<Map<String, String>> markAllEmployeeMessagesRead(@Path("businessId") Long businessId,
                                                          @Path("employeeId") Long employeeId);

    @Multipart
    @POST("api/messages/upload")
    Call<SubshopMessage> uploadSubshopMessage(
            @Part("businessId") RequestBody businessId,
            @Part("employeeId") RequestBody employeeId,
            @Part("senderName") RequestBody senderName,
            @Part("senderRole") RequestBody senderRole,
            @Part("messageType") RequestBody messageType,
            @Part("messageText") RequestBody messageText,
            @Part MultipartBody.Part file
    );

    // ============================
    // ======== COMMISSIONS =======
    // ============================
    @GET("api/commissions/business/{businessId}/employee/{employeeId}/summary")
    Call<Map<String, Object>> getCommissionSummary(@Path("businessId") Long businessId,
                                                   @Path("employeeId") Long employeeId,
                                                   @Query("year") int year,
                                                   @Query("month") int month);

    @GET("api/commissions/business/{businessId}/employee/{employeeId}/withdrawals")
    Call<List<CommissionWithdrawal>> getCommissionWithdrawals(@Path("businessId") Long businessId,
                                                              @Path("employeeId") Long employeeId);

    @GET("api/commissions/business/{businessId}/withdrawals/pending")
    Call<List<CommissionWithdrawal>> getPendingCommissionWithdrawals(@Path("businessId") Long businessId);

    @POST("api/commissions/withdrawals")
    Call<CommissionWithdrawal> requestCommissionWithdrawal(@Body CommissionWithdrawal request);

    @PUT("api/commissions/withdrawals/{id}/mark-paid")
    Call<CommissionWithdrawal> markCommissionWithdrawalPaid(@Path("id") Long withdrawalId);

    @PUT("api/commissions/withdrawals/{id}/review")
    Call<CommissionWithdrawal> reviewCommissionWithdrawal(@Path("id") Long withdrawalId,
                                                          @Body Map<String, Object> request);

    // ============================
    // ======== CUSTOMER ORDERS ===
    // ============================
    @POST("api/orders")
    Call<CustomerOrder> createCustomerOrder(@Body CustomerOrderCreateRequest request);

    @PUT("api/orders/{orderId}/mpesa/paid")
    Call<CustomerOrder> markMpesaPaid(@Path("orderId") Long orderId,
                                         @Body CustomerOrderPaymentPaidRequest request);

    @PUT("api/orders/{orderId}/admin/confirm")
    Call<CustomerOrder> adminConfirmOrder(@Path("orderId") Long orderId);

    @PUT("api/orders/{orderId}/admin/shipping-status")
    Call<CustomerOrder> adminUpdateShipping(@Path("orderId") Long orderId,
                                              @Body CustomerOrderShippingStatusRequest request);

    @PUT("api/orders/{orderId}/admin/complete")
    Call<CustomerOrder> adminCompleteOrder(@Path("orderId") Long orderId);

    @GET("api/orders/business/{businessId}")
    Call<List<CustomerOrder>> getCustomerOrdersForBusiness(@Path("businessId") Long businessId);

    // ============================
    // ======== SUBSHOPS ==========
    // ============================
    @POST("api/subshops/register")
    Call<Map<String, Object>> registerSubshopAccount(@Body SubshopAccountRegisterRequest request);

    @POST("api/subshops/login")
    Call<SubshopAccountLoginResponse> loginSubshopAccount(@Body SubshopAccountLoginRequest request);

    @GET("api/subshops/business/{businessId}")
    Call<List<SubshopAccountItem>> getSubshopAccounts(@Path("businessId") Long businessId);

    @DELETE("api/subshops/{accountId}")
    Call<Map<String, Object>> deleteSubshopAccount(@Path("accountId") Long accountId,
                                                   @Query("businessId") Long businessId);
}
