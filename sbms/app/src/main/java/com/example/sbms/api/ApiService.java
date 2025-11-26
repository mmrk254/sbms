package com.example.sbms.api;

import com.example.sbms.Business;
import com.example.sbms.model.BusinessStats;
import com.example.sbms.model.Cashflow;
import com.example.sbms.model.Employee;
import com.example.sbms.model.Expense;
import com.example.sbms.model.Payment;
import com.example.sbms.model.Product;
import com.example.sbms.model.SaleRecord;

import java.util.List;
import java.util.Map;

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

    @GET("api/sales/{businessId}/today")
    Call<List<SaleRecord>> getTodaySales(@Path("businessId") Long businessId);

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
    @GET("api/auth/top-businesses")
    Call<List<BusinessStats>> getTopBusinesses(@Query("limit") int limit);

    @GET("api/auth/business/{id}")
    Call<Business> getBusinessById(@Path("id") Long id);

    @PUT("api/auth/business/{id}/name")
    Call<Map<String, Object>> updateBusinessName(@Path("id") Long id,
                                                 @Body Map<String, String> request);

    @PUT("api/auth/business/{id}/category")
    Call<Map<String, Object>> updateBusinessCategory(@Path("id") Long id,
                                                     @Body Map<String, String> request);

    @PUT("api/auth/business/{id}/info")
    Call<Map<String, Object>> updateBusinessInfo(@Path("id") Long id,
                                                 @Body Map<String, String> request);

    @DELETE("api/auth/business/{id}")
    Call<Map<String, String>> deleteBusinessAccount(@Path("id") Long id);
}