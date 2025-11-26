package com.example.sbms;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private Button btnLogin, btnRegister;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        setupClickListeners();
        startAnimations();
    }

    private void initViews() {
        btnLogin = findViewById(R.id.btnLogin);
        btnRegister = findViewById(R.id.btnRegister);
    }

    private void setupClickListeners() {
        btnLogin.setOnClickListener(v -> {
            animateButton(v);
            // Navigate to LoginActivity
            Intent intent = new Intent(MainActivity.this, LoginActivity.class);
            startActivity(intent);
        });

        btnRegister.setOnClickListener(v -> {
            animateButton(v);
            // Navigate to RegisterActivity
            Intent intent = new Intent(MainActivity.this, RegisterActivity.class);
            startActivity(intent);
        });
    }

    private void startAnimations() {
        // Fade in animation for the root view
        View rootView = findViewById(android.R.id.content);
        rootView.setAlpha(0f);
        rootView.animate()
                .alpha(1f)
                .setDuration(800)
                .start();

        // Slide up animation for buttons
        btnLogin.setTranslationY(100f);
        btnRegister.setTranslationY(100f);

        btnLogin.animate()
                .translationY(0f)
                .setDuration(600)
                .setStartDelay(400)
                .start();

        btnRegister.animate()
                .translationY(0f)
                .setDuration(600)
                .setStartDelay(500)
                .start();
    }

    private void animateButton(View button) {
        // Scale animation for button press
        button.animate()
                .scaleX(0.95f)
                .scaleY(0.95f)
                .setDuration(100)
                .withEndAction(() -> button.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(100)
                        .start())
                .start();
    }
}
