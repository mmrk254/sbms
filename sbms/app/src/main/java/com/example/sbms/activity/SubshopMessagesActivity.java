package com.example.sbms.activity;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.SubshopMessage;
import com.example.sbms.utils.PreferencesManager;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SubshopMessagesActivity extends AppCompatActivity {

    private RecyclerView rv;
    private TextView tvEmpty;
    private MessagesAdapter adapter;
    private final List<SubshopMessage> items = new ArrayList<>();
    private ApiService apiService;
    private long businessId;
    private long employeeId;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_subshop_messages);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Messages");
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        rv = findViewById(R.id.rvMessages);
        tvEmpty = findViewById(R.id.tvEmpty);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MessagesAdapter(items);
        rv.setAdapter(adapter);

        PreferencesManager prefs = new PreferencesManager(this);
        businessId = getIntent().getLongExtra("business_id", prefs.getBusinessId());
        employeeId = getIntent().getLongExtra("employee_id", prefs.getSubshopEmployeeId());

        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);
        loadMessages();
    }

    private void loadMessages() {
        if (businessId <= 0 || employeeId <= 0) {
            tvEmpty.setVisibility(View.VISIBLE);
            tvEmpty.setText("Unable to load messages");
            return;
        }

        apiService.getEmployeeMessages(businessId, employeeId).enqueue(new Callback<List<SubshopMessage>>() {
            @Override
            public void onResponse(Call<List<SubshopMessage>> call, Response<List<SubshopMessage>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    items.clear();
                    // Show only messages coming from owner/admin.
                    for (SubshopMessage m : response.body()) {
                        String sender = m.getSenderName() != null ? m.getSenderName().trim() : "";
                        if (!sender.equalsIgnoreCase("Owner")
                                && !sender.equalsIgnoreCase("Admin")
                                && !sender.equalsIgnoreCase("Main Business")) {
                            continue;
                        }
                        items.add(m);
                    }
                    adapter.notifyDataSetChanged();
                    tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                    if (items.isEmpty()) tvEmpty.setText("No messages from main account");
                } else {
                    tvEmpty.setVisibility(View.VISIBLE);
                    tvEmpty.setText("No messages available");
                }
            }

            @Override
            public void onFailure(Call<List<SubshopMessage>> call, Throwable t) {
                tvEmpty.setVisibility(View.VISIBLE);
                tvEmpty.setText("Failed to load messages");
                Toast.makeText(SubshopMessagesActivity.this, "Network error", Toast.LENGTH_SHORT).show();
            }
        });
    }

    static class MessagesAdapter extends RecyclerView.Adapter<MessagesAdapter.VH> {
        private final List<SubshopMessage> data;

        MessagesAdapter(List<SubshopMessage> data) { this.data = data; }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull android.view.ViewGroup parent, int viewType) {
            View v = android.view.LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_subshop_message, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            SubshopMessage m = data.get(position);
            holder.tvSender.setText(m.getSenderName() != null ? m.getSenderName() : "Owner");
            holder.tvMessage.setText(m.getMessageText() != null ? m.getMessageText() : "");
            holder.tvTime.setText(m.getCreatedAt() != null ? m.getCreatedAt() : "");
        }

        @Override
        public int getItemCount() { return data.size(); }

        static class VH extends RecyclerView.ViewHolder {
            TextView tvSender, tvMessage, tvTime;
            VH(@NonNull View itemView) {
                super(itemView);
                tvSender = itemView.findViewById(R.id.tvSender);
                tvMessage = itemView.findViewById(R.id.tvMessage);
                tvTime = itemView.findViewById(R.id.tvTime);
            }
        }
    }
}

