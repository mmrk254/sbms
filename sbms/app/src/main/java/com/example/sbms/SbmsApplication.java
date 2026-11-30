package com.example.sbms;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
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
        com.example.sbms.utils.SecureTokenStore.initialize(this);
        scheduleNotificationSync();
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
                if (shouldSkip(activity)) return;
                applySystemBarInsets(activity);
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
        return activity instanceof OnboardingActivity
                || activity instanceof com.example.sbms.activity.ChatActivity
                || activity instanceof ChatbotActivity;
    }

    private void applySystemBarInsets(Activity activity) {
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) return;

        View root = content.getChildAt(0);
        if (root == null) return;

        WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);
        activity.getWindow().setStatusBarColor(ContextCompat.getColor(activity, android.R.color.white));
        activity.getWindow().setNavigationBarColor(ContextCompat.getColor(activity, android.R.color.white));
        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(activity.getWindow(), activity.getWindow().getDecorView());
        bars.setAppearanceLightStatusBars(true);
        bars.setAppearanceLightNavigationBars(true);

        Toolbar toolbar = root.findViewById(R.id.toolbar);
        if (toolbar != null) {
            toolbar.setTitleTextAppearance(activity, R.style.AppToolbarTitleText);
        }

        final int rootPaddingLeft = root.getPaddingLeft();
        final int rootPaddingTop = root.getPaddingTop();
        final int rootPaddingRight = root.getPaddingRight();
        final int rootPaddingBottom = root.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets safeInsets = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );

            root.setPadding(
                    rootPaddingLeft + safeInsets.left,
                    rootPaddingTop + safeInsets.top,
                    rootPaddingRight + safeInsets.right,
                    rootPaddingBottom + safeInsets.bottom
            );
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
    }
}
