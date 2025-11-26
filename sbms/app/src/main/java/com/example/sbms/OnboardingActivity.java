package com.example.sbms;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

public class OnboardingActivity extends AppCompatActivity {

    private ViewPager2 viewPager;
    private LinearLayout dotContainer;
    private Button btnSkip;

    private OnboardingPage[] pages = {
            new OnboardingPage(
                    "SBMS",
                    "Welcome to SBMS",
                    "Smart Business Management System - Your all-in-one solution for modern business operations",
                    "🚀"
            ),
            new OnboardingPage(
                    "SBMS",
                    "Your Business Management Made Easier",
                    "Streamline operations, automate processes, and make data-driven decisions with our comprehensive management platform",
                    "⚡"
            )
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);

        initViews();
        setupViewPager();
        setupDotIndicator();
        setupSkipButton();
    }

    private void initViews() {
        viewPager = findViewById(R.id.viewPager);
        dotContainer = findViewById(R.id.dotContainer);
        btnSkip = findViewById(R.id.btnSkip);
    }

    private void setupViewPager() {
        OnboardingAdapter adapter = new OnboardingAdapter();
        viewPager.setAdapter(adapter);

        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                updateDots(position);
                updateSkipButton(position);
            }
        });
    }

    private void setupDotIndicator() {
        for (int i = 0; i < pages.length; i++) {
            View dot = new View(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    dpToPx(12), dpToPx(12)
            );
            params.setMargins(dpToPx(6), 0, dpToPx(6), 0);
            dot.setLayoutParams(params);

            GradientDrawable dotBackground = new GradientDrawable();
            dotBackground.setShape(GradientDrawable.OVAL);
            dotBackground.setColor(Color.parseColor("#66FFFFFF"));
            dot.setBackground(dotBackground);

            dotContainer.addView(dot);
        }
        updateDots(0);
    }

    private void updateDots(int position) {
        for (int i = 0; i < dotContainer.getChildCount(); i++) {
            View dot = dotContainer.getChildAt(i);
            GradientDrawable background = new GradientDrawable();
            background.setShape(GradientDrawable.OVAL);

            if (i == position) {
                background.setColor(Color.WHITE);
                dot.animate().scaleX(1.3f).scaleY(1.3f).setDuration(300);
            } else {
                background.setColor(Color.parseColor("#66FFFFFF"));
                dot.animate().scaleX(1.0f).scaleY(1.0f).setDuration(300);
            }
            dot.setBackground(background);
        }
    }

    private void updateSkipButton(int position) {
        if (position == pages.length - 1) {
            btnSkip.setVisibility(View.VISIBLE);
            btnSkip.animate().alpha(1.0f).translationY(0).setDuration(300);
        } else {
            btnSkip.animate().alpha(0.0f).translationY(50).setDuration(300)
                    .withEndAction(() -> btnSkip.setVisibility(View.GONE));
        }
    }

    private void setupSkipButton() {
        btnSkip.setOnClickListener(v -> {
            Intent intent = new Intent(OnboardingActivity.this, MainActivity.class);
            startActivity(intent);
            finish();
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        });
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }

    private class OnboardingAdapter extends RecyclerView.Adapter<OnboardingViewHolder> {
        @NonNull
        @Override
        public OnboardingViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.slide_layout, parent, false);
            return new OnboardingViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull OnboardingViewHolder holder, int position) {
            holder.bind(pages[position]);
        }

        @Override
        public int getItemCount() {
            return pages.length;
        }
    }

    private class OnboardingViewHolder extends RecyclerView.ViewHolder {
        private TextView tvLogo, tvTitle, tvSubtitle, tvIllustration;

        public OnboardingViewHolder(@NonNull View itemView) {
            super(itemView);
            tvLogo = itemView.findViewById(R.id.tvLogo);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvSubtitle = itemView.findViewById(R.id.tvSubtitle);
            tvIllustration = itemView.findViewById(R.id.tvIllustration);
        }

        public void bind(OnboardingPage page) {
            tvLogo.setText(page.logo);
            tvTitle.setText(page.title);
            tvSubtitle.setText(page.subtitle);
            tvIllustration.setText(page.illustration);

            // Add entrance animation
            itemView.setAlpha(0f);
            itemView.setTranslationY(100f);
            itemView.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(600)
                    .start();
        }
    }

    private static class OnboardingPage {
        String logo, title, subtitle, illustration;

        OnboardingPage(String logo, String title, String subtitle, String illustration) {
            this.logo = logo;
            this.title = title;
            this.subtitle = subtitle;
            this.illustration = illustration;
        }
    }
}

