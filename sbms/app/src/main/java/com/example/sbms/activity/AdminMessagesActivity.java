package com.example.sbms.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.Employee;
import com.example.sbms.model.SubshopAccountItem;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AdminMessagesActivity extends AppCompatActivity {

    private RecyclerView rvContacts;
    private TextView tvEmpty;
    private final List<Employee> contacts = new ArrayList<>();
    private ContactsAdapter adapter;
    private ApiService apiService;
    private long businessId;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_messages);

        businessId = getIntent().getLongExtra("business_id", -1L);
        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Subshop Messages");
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        rvContacts = findViewById(R.id.rvContacts);
        tvEmpty = findViewById(R.id.tvEmpty);
        rvContacts.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ContactsAdapter();
        rvContacts.setAdapter(adapter);

        loadContacts();
    }

    private void loadContacts() {
        if (businessId <= 0) return;
        apiService.getSubshopAccounts(businessId).enqueue(new Callback<List<SubshopAccountItem>>() {
            @Override
            public void onResponse(Call<List<SubshopAccountItem>> call, Response<List<SubshopAccountItem>> response) {
                contacts.clear();
                if (response.isSuccessful() && response.body() != null) {
                    for (SubshopAccountItem item : response.body()) {
                        if (item.getEmployeeId() == null) continue;
                        Employee e = new Employee();
                        e.setId(item.getEmployeeId());
                        e.setFullName(item.getEmployeeName());
                        e.setEmail(item.getEmployeeEmail());
                        e.setStatus(item.getEmployeeStatus());
                        contacts.add(e);
                    }
                }
                adapter.notifyDataSetChanged();
                tvEmpty.setVisibility(contacts.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onFailure(Call<List<SubshopAccountItem>> call, Throwable t) {
                tvEmpty.setVisibility(View.VISIBLE);
                tvEmpty.setText("Failed to load contacts");
            }
        });
    }

    class ContactsAdapter extends RecyclerView.Adapter<ContactsAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull android.view.ViewGroup parent, int viewType) {
            View v = getLayoutInflater().inflate(R.layout.item_admin_contact, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Employee e = contacts.get(position);
            holder.tvName.setText(e.getFullName() != null ? e.getFullName() : "Subshop");
            holder.tvEmail.setText(e.getEmail() != null ? e.getEmail() : "");
            holder.itemView.setOnClickListener(v -> {
                Intent i = new Intent(AdminMessagesActivity.this, ChatActivity.class);
                i.putExtra("business_id", businessId);
                i.putExtra("employee_id", e.getId());
                i.putExtra("employee_name", e.getFullName());
                i.putExtra("is_admin", true);
                startActivity(i);
            });
        }

        @Override
        public int getItemCount() { return contacts.size(); }

        class VH extends RecyclerView.ViewHolder {
            TextView tvName, tvEmail;
            VH(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tvContactName);
                tvEmail = itemView.findViewById(R.id.tvContactEmail);
            }
        }
    }
}

