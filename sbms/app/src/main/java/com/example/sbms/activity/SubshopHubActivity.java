package com.example.sbms.activity;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.example.sbms.R;
import com.example.sbms.utils.PreferencesManager;

public class SubshopHubActivity extends AppCompatActivity {

    private long businessId = -1L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_subshop_hub);

        businessId = getIntent().getLongExtra("business_id", -1L);
        if (businessId == -1L) businessId = new PreferencesManager(this).getBusinessId();

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        findViewById(R.id.btnRegisterSubshops).setOnClickListener(v -> {
            Intent intent = new Intent(this, SubshopRegisterActivity.class);
            intent.putExtra("business_id", businessId);
            startActivity(intent);
        });

        findViewById(R.id.btnMessageSubshop).setOnClickListener(v -> {
            Intent intent = new Intent(this, AdminMessagesActivity.class);
            intent.putExtra("business_id", businessId);
            startActivity(intent);
        });

        findViewById(R.id.btnViewSubshops).setOnClickListener(v -> {
            Intent intent = new Intent(this, ViewSubshopsActivity.class);
            intent.putExtra("business_id", businessId);
            startActivity(intent);
        });
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}
