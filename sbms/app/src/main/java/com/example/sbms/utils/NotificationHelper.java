package com.example.sbms.utils;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.example.sbms.R;
import com.example.sbms.model.CommissionWithdrawal;
import com.example.sbms.model.CustomerOrder;
import com.example.sbms.model.SaleRecord;
import com.example.sbms.model.SubshopMessage;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class NotificationHelper {
    public static final String PREF_NOTIFICATIONS = "SBMSNotifications";
    public static final String PHONE_NOTIFY_CHANNEL = "sbms_all_notifications";

    private NotificationHelper() {
    }

    public static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    PHONE_NOTIFY_CHANNEL,
                    "SBMS Notifications",
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            channel.setDescription("Sales, orders, messages, and commission alerts");
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    public static String buildSaleTitle(SaleRecord sale) {
        if (sale == null || sale.getEmployeeId() == null || sale.getEmployeeId() <= 0) {
            return "Sale recorded";
        }
        String employeeName = sale.getEmployeeName();
        if (employeeName == null || employeeName.trim().isEmpty()) {
            employeeName = "subshop user";
        }
        return "Sale from " + employeeName.trim();
    }

    public static String buildSaleDetail(SaleRecord sale) {
        if (sale == null) return "New sale recorded";
        String customer = sale.getCustomerName();
        if (customer == null || customer.trim().isEmpty()) {
            customer = "Walk-in customer";
        }
        return customer + " - KES " + String.format(Locale.getDefault(), "%.2f", sale.getAmountPaidKes());
    }

    public static String buildMessageTitle(SubshopMessage msg) {
        String role = msg != null && msg.getSenderRole() != null ? msg.getSenderRole().trim() : "";
        String sender = msg != null && msg.getSenderName() != null && !msg.getSenderName().trim().isEmpty()
                ? msg.getSenderName().trim()
                : "Subshop";
        if ("CUSTOMER".equalsIgnoreCase(role)) {
            return "Order from " + sender;
        }
        return "Message from " + sender;
    }

    public static String buildMessageDetail(SubshopMessage msg) {
        if (msg == null) return "";
        String body = msg.getMessageText() == null ? "" : msg.getMessageText().trim();
        if (body.isEmpty()) {
            body = "Open SBMS to view the latest update.";
        }
        return body;
    }

    public static String buildCommissionDetail(CommissionWithdrawal withdrawal) {
        return "Employee #" + withdrawal.getEmployeeId()
                + " requested KES "
                + String.format(Locale.getDefault(), "%.2f", withdrawal.getAmount());
    }

    public static String buildOrderTitle(CustomerOrder order) {
        return "New customer order";
    }

    public static String buildOrderDetail(CustomerOrder order) {
        if (order == null) return "A new order was placed.";
        String customer = order.getCustomerName() == null || order.getCustomerName().trim().isEmpty()
                ? "Customer"
                : order.getCustomerName().trim();
        double total = order.getTotalAmountKes() == null ? 0 : order.getTotalAmountKes();
        return customer + " placed order #" + order.getId()
                + " worth KES "
                + String.format(Locale.getDefault(), "%.2f", total);
    }

    public static String formatTime(long timestamp) {
        if (timestamp <= 0) return "";
        return new SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(new Date(timestamp));
    }

    public static void notifyIfNew(Context context, long businessId, String uniqueKey, String title, String detail) {
        if (businessId <= 0 || uniqueKey == null || uniqueKey.trim().isEmpty()) {
            return;
        }
        ensureChannel(context);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        String prefKey = "phone_notified_" + businessId + "_" + uniqueKey;
        android.content.SharedPreferences sp = context.getSharedPreferences(PREF_NOTIFICATIONS, Context.MODE_PRIVATE);
        if (sp.getBoolean(prefKey, false)) {
            return;
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, PHONE_NOTIFY_CHANNEL)
                .setSmallIcon(R.drawable.ic_notifications)
                .setContentTitle(title)
                .setContentText(detail)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(detail))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT);

        NotificationManagerCompat.from(context).notify(Math.abs(prefKey.hashCode()), builder.build());
        sp.edit().putBoolean(prefKey, true).apply();
    }
}
