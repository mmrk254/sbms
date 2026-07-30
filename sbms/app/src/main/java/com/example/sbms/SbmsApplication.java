package com.example.sbms;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewGroup.LayoutParams;

import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowCompat;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.example.sbms.workers.NotificationSyncWorker;

import java.util.concurrent.TimeUnit;

public class SbmsApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        scheduleNotificationSync();
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
                if (shouldSkip(activity)) return;
                applyStatusBarInsets(activity);
            }

            @Override public void onActivityStarted(Activity activity) {}
            @Override public void onActivityResumed(Activity activity) {}
            @Override public void onActivityPaused(Activity activity) {}
            @Override public void onActivityStopped(Activity activity) {}
            @Override public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}
            @Override public void onActivityDestroyed(Activity activity) {}
        });
    }

    private void scheduleNotificationSync() {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        OneTimeWorkRequest initialSync = new OneTimeWorkRequest.Builder(NotificationSyncWorker.class)
                .setConstraints(constraints)
                .build();

        PeriodicWorkRequest periodicSync = new PeriodicWorkRequest.Builder(
                NotificationSyncWorker.class,
                15,
                TimeUnit.MINUTES
        ).setConstraints(constraints).build();

        WorkManager workManager = WorkManager.getInstance(this);
        workManager.enqueueUniqueWork("sbms_notification_sync_boot", ExistingWorkPolicy.KEEP, initialSync);
        workManager.enqueueUniquePeriodicWork(
                "sbms_notification_sync",
                ExistingPeriodicWorkPolicy.KEEP,
                periodicSync
        );
    }

    private boolean shouldSkip(Activity activity) {
        return activity instanceof MainActivity
                || activity instanceof OnboardingActivity
                || activity instanceof LoginActivity
                || activity instanceof RegisterActivity;
    }

    private void applyStatusBarInsets(Activity activity) {
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) return;
        View root = content.getChildAt(0);
        if (root == null) return;

        // Draw behind the status bar, then extend the toolbar to create the dashboard-like strip on modern Android.
        WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);
        activity.getWindow().setStatusBarColor(ContextCompat.getColor(activity, R.color.primary_purple_dark));

        Toolbar toolbar = root.findViewById(R.id.toolbar);
        if (toolbar != null) {
            toolbar.setTitleTextAppearance(activity, R.style.AppToolbarTitleText);
            final int originalHeight = toolbar.getLayoutParams() != null
                    ? toolbar.getLayoutParams().height
                    : LayoutParams.WRAP_CONTENT;
            final int originalPaddingTop = toolbar.getPaddingTop();
            ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
                int topInset = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
                toolbar.setPadding(
                        toolbar.getPaddingLeft(),
                        originalPaddingTop + topInset,
                        toolbar.getPaddingRight(),
                        toolbar.getPaddingBottom()
                );
                LayoutParams params = toolbar.getLayoutParams();
                if (params != null && originalHeight > 0) {
                    params.height = originalHeight + topInset;
                    toolbar.setLayoutParams(params);
                }
                return insets;
            });
            ViewCompat.requestApplyInsets(root);
        }
    }
}
