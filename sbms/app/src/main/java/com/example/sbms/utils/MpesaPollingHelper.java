package com.example.sbms.utils;

import android.app.Activity;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import com.example.sbms.activity.ReceiptActivity;
import com.example.sbms.api.ApiClient;

import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Polls the backend STK status endpoint after initiating an M-Pesa STK Push.
 *
 * Usage (call right after getting a checkoutRequestId back from initiateStkPush):
 *
 *   MpesaPollingHelper.startPolling(
 *       this,                   // Activity context
 *       checkoutRequestId,
 *       productName,
 *       customerName,
 *       quantity,
 *       amountPaid             // e.g. "500.00"
 *   );
 */
public class MpesaPollingHelper {

    // Poll every 3 seconds, give up after 3 minutes (60 attempts)
    private static final int POLL_INTERVAL_MS  = 3_000;
    private static final int MAX_ATTEMPTS      = 60;

    private static final OkHttpClient client = new OkHttpClient();

    public static void startPolling(
            Activity activity,
            String checkoutRequestId,
            String productName,
            String customerName,
            int    quantity,
            String amountPaid) {

        Handler handler = new Handler(Looper.getMainLooper());
        String baseUrl   = ApiClient.getRetrofitInstance().baseUrl().toString();
        String statusUrl = baseUrl + "payments/mpesa/stk-status?checkoutRequestId="
                + checkoutRequestId;

        Runnable[] pollRef = new Runnable[1];
        int[]      attempts = {0};

        pollRef[0] = () -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;

            attempts[0]++;
            if (attempts[0] > MAX_ATTEMPTS) {
                activity.runOnUiThread(() ->
                        Toast.makeText(activity,
                                "M-Pesa payment timed out. Please check your M-Pesa messages.",
                                Toast.LENGTH_LONG).show());
                return;
            }

            Request request = new Request.Builder().url(statusUrl).build();
            client.newCall(request).enqueue(new Callback() {

                @Override
                public void onFailure(Call call, IOException e) {
                    // Retry silently
                    handler.postDelayed(pollRef[0], POLL_INTERVAL_MS);
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    if (!response.isSuccessful() || response.body() == null) {
                        handler.postDelayed(pollRef[0], POLL_INTERVAL_MS);
                        return;
                    }

                    String body = response.body().string();
                    try {
                        JSONObject json   = new JSONObject(body);
                        String     status = json.optString("status", "PENDING");

                        switch (status) {
                            case "SUCCESS":
                                // Payment confirmed — navigate to receipt
                                activity.runOnUiThread(() -> {
                                    Toast.makeText(activity,
                                            "Payment confirmed!", Toast.LENGTH_SHORT).show();
                                    openReceipt(activity, productName, customerName,
                                            quantity, amountPaid);
                                });
                                break;

                            case "CANCELLED":
                                activity.runOnUiThread(() ->
                                        Toast.makeText(activity,
                                                "M-Pesa payment was cancelled.",
                                                Toast.LENGTH_LONG).show());
                                break;

                            case "INSUFFICIENT_BALANCE":
                                activity.runOnUiThread(() ->
                                        Toast.makeText(activity,
                                                "M-Pesa payment failed: insufficient balance.",
                                                Toast.LENGTH_LONG).show());
                                break;

                            case "TIMEOUT":
                                activity.runOnUiThread(() ->
                                        Toast.makeText(activity,
                                                "M-Pesa request timed out. Please confirm your PIN entry and try again.",
                                                Toast.LENGTH_LONG).show());
                                break;

                            case "FAILED":
                                activity.runOnUiThread(() ->
                                        Toast.makeText(activity,
                                                "M-Pesa payment failed. Please try again.",
                                                Toast.LENGTH_LONG).show());
                                break;

                            default:
                                // Still PENDING — poll again
                                handler.postDelayed(pollRef[0], POLL_INTERVAL_MS);
                                break;
                        }

                    } catch (Exception e) {
                        handler.postDelayed(pollRef[0], POLL_INTERVAL_MS);
                    }
                }
            });
        };

        // Kick off first poll after a short delay (give callback time to arrive)
        handler.postDelayed(pollRef[0], POLL_INTERVAL_MS);
    }

    private static void openReceipt(Activity activity, String productName,
                                    String customerName, int quantity, String amountPaid) {
        Intent intent = new Intent(activity, ReceiptActivity.class);
        intent.putExtra("product_name",  productName);
        intent.putExtra("customer_name", customerName);
        intent.putExtra("quantity",      quantity);
        intent.putExtra("amount_paid",   amountPaid);
        intent.putExtra("category",      "M-Pesa");
        activity.startActivity(intent);
    }
}
