package com.example.sbms;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.bumptech.glide.load.DecodeFormat;
import com.bumptech.glide.Glide;

public class OnboardingActivity extends AppCompatActivity {

    private ViewPager2 viewPager;
    private LinearLayout dotContainer;
    private Button btnSkip;

    private OnboardingPage[] pages = {
            new OnboardingPage(
                    "Welcome to SBMS",
                    "Smart Business Management System  Your all-in-one solution for modern business operations",
                    R.drawable.on1
            ),
            new OnboardingPage(
                    "Your Business Management Made Easier",
                    "Streamline operations, automate processes, and make data-driven decisions with our comprehensive management platform",
                    R.drawable.on2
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
        viewPager.setOffscreenPageLimit(1);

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
            } else {
                background.setColor(Color.parseColor("#66FFFFFF"));
            }
            dot.setBackground(background);
        }
    }

    private void updateSkipButton(int position) {
        if (position == pages.length - 1) {
            btnSkip.setVisibility(View.VISIBLE);
        } else {
            btnSkip.setVisibility(View.GONE);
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
        private ImageView ivBackground;
        private ImageView ivLogo;
        private TextView tvTitle, tvSubtitle;

        public OnboardingViewHolder(@NonNull View itemView) {
            super(itemView);
            ivBackground = itemView.findViewById(R.id.ivBackground);
            ivLogo = itemView.findViewById(R.id.ivLogo);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvSubtitle = itemView.findViewById(R.id.tvSubtitle);
        }

        public void bind(OnboardingPage page) {
            Glide.with(itemView)
                    .load(page.backgroundResId)
                    .centerCrop()
                    .format(DecodeFormat.PREFER_RGB_565)
                    .thumbnail(0.25f)
                    .dontAnimate()
                    .into(ivBackground);
            Glide.with(itemView)
                    .load(R.drawable.sbms_logo)
                    .fitCenter()
                    .format(DecodeFormat.PREFER_RGB_565)
                    .dontAnimate()
                    .into(ivLogo);
            tvTitle.setText(page.title);
            tvSubtitle.setText(page.subtitle);

            // Keep it static for smooth swiping (no entrance animations)
            itemView.setAlpha(1f);
            itemView.setTranslationY(0f);
        }
    }

    private static class OnboardingPage {
        String title, subtitle;
        int backgroundResId;

        OnboardingPage(String title, String subtitle, int backgroundResId) {
            this.title = title;
            this.subtitle = subtitle;
            this.backgroundResId = backgroundResId;
        }
    }
}
