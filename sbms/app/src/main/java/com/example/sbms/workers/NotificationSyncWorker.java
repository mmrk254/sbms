package com.example.sbms.workers;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.CommissionWithdrawal;
import com.example.sbms.model.CustomerOrder;
import com.example.sbms.model.SaleRecord;
import com.example.sbms.model.SubshopMessage;
import com.example.sbms.utils.NotificationHelper;
import com.example.sbms.utils.PreferencesManager;
import com.example.sbms.utils.TimestampParser;

import java.io.IOException;
import java.util.List;

import retrofit2.Response;

public class NotificationSyncWorker extends Worker {

    public NotificationSyncWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        PreferencesManager prefs = new PreferencesManager(context);
        long businessId = prefs.getBusinessId();
        if (businessId <= 0) {
            return Result.success();
        }

        android.content.SharedPreferences notificationPrefs =
                context.getSharedPreferences(NotificationHelper.PREF_NOTIFICATIONS, Context.MODE_PRIVATE);
        boolean initialized = notificationPrefs.getBoolean("notification_sync_initialized_" + businessId, false);

        ApiService apiService = ApiClient.getRetrofitInstance().create(ApiService.class);

        try {
            syncOwnerMessages(apiService, businessId, initialized);
            syncOwnerSales(apiService, businessId, initialized);
            syncOwnerCommissions(apiService, businessId, initialized);
            syncOwnerOrders(apiService, businessId, initialized);
            if (!initialized) {
                notificationPrefs.edit().putBoolean("notification_sync_initialized_" + businessId, true).apply();
            }
            return Result.success();
        } catch (IOException e) {
            return Result.retry();
        } catch (Exception e) {
            return Result.failure();
        }
    }

    private void syncOwnerMessages(ApiService apiService, long businessId, boolean notify) throws IOException {
        Response<List<SubshopMessage>> response = apiService.getBusinessMessages(businessId).execute();
        if (!response.isSuccessful() || response.body() == null) {
            return;
        }
        for (SubshopMessage msg : response.body()) {
            if (msg == null || msg.isReadByOwner()) continue;
            String role = msg.getSenderRole() == null ? "" : msg.getSenderRole();
            if ("OWNER".equalsIgnoreCase(role)) continue;
            long timestamp = TimestampParser.parseToMillis(msg.getCreatedAt());
            String key = "msg_" + (msg.getId() != null ? msg.getId() : (timestamp + "_" + role));
            if (notify) {
                NotificationHelper.notifyIfNew(
                        getApplicationContext(),
                        businessId,
                        key,
                        NotificationHelper.buildMessageTitle(msg),
                        NotificationHelper.buildMessageDetail(msg)
                );
            } else {
                rememberKey(businessId, key);
            }
        }
    }

    private void syncOwnerSales(ApiService apiService, long businessId, boolean notify) throws IOException {
        Response<List<SaleRecord>> response = apiService.getSalesForBusiness(businessId).execute();
        if (!response.isSuccessful() || response.body() == null) {
            return;
        }
        int count = 0;
        for (SaleRecord sale : response.body()) {
            if (sale == null) continue;
            Long saleId = sale.getId();
            Long timestamp = sale.getTimestampMillis();
            String key = "sale_" + (saleId != null ? saleId : timestamp);
            if (notify) {
                NotificationHelper.notifyIfNew(
                        getApplicationContext(),
                        businessId,
                        key,
                        NotificationHelper.buildSaleTitle(sale),
                        NotificationHelper.buildSaleDetail(sale)
                );
            } else {
                rememberKey(businessId, key);
            }
            count++;
            if (count >= 12) {
                break;
            }
        }
    }

    private void syncOwnerCommissions(ApiService apiService, long businessId, boolean notify) throws IOException {
        Response<List<CommissionWithdrawal>> response = apiService.getPendingCommissionWithdrawals(businessId).execute();
        if (!response.isSuccessful() || response.body() == null) {
            return;
        }
        for (CommissionWithdrawal withdrawal : response.body()) {
            if (withdrawal == null || withdrawal.getId() == null) continue;
            String key = "commission_" + withdrawal.getId();
            if (notify) {
                NotificationHelper.notifyIfNew(
                        getApplicationContext(),
                        businessId,
                        key,
                        "Commission withdrawal request",
                        NotificationHelper.buildCommissionDetail(withdrawal)
                );
            } else {
                rememberKey(businessId, key);
            }
        }
    }

    private void syncOwnerOrders(ApiService apiService, long businessId, boolean notify) throws IOException {
        Response<List<CustomerOrder>> response = apiService.getCustomerOrdersForBusiness(businessId).execute();
        if (!response.isSuccessful() || response.body() == null) {
            return;
        }
        int count = 0;
        for (CustomerOrder order : response.body()) {
            if (order == null || order.getId() == null) continue;
            String status = order.getOrderStatus() == null ? "PLACED" : order.getOrderStatus();
            String key = "order_" + order.getId() + "_" + status;
            if (notify) {
                NotificationHelper.notifyIfNew(
                        getApplicationContext(),
                        businessId,
                        key,
                        NotificationHelper.buildOrderTitle(order),
                        NotificationHelper.buildOrderDetail(order)
                );
            } else {
                rememberKey(businessId, key);
            }
            count++;
            if (count >= 12) {
                break;
            }
        }
    }

    private void rememberKey(long businessId, String uniqueKey) {
        Context context = getApplicationContext();
        context.getSharedPreferences(NotificationHelper.PREF_NOTIFICATIONS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("phone_notified_" + businessId + "_" + uniqueKey, true)
                .apply();
    }
}
