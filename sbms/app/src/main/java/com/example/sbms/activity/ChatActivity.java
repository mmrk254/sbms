package com.example.sbms.activity;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.sbms.R;
import com.example.sbms.api.ApiClient;
import com.example.sbms.api.ApiService;
import com.example.sbms.model.SubshopMessage;
import com.example.sbms.utils.PreferencesManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChatActivity extends AppCompatActivity {

    private RecyclerView rvMessages;
    private EditText etMessage;
    private ImageButton btnSend;
    private ImageButton btnImage;
    private ImageButton btnAudio;
    private final List<SubshopMessage> messages = new ArrayList<>();
    private MessagesAdapter adapter;
    private ApiService apiService;
    private long businessId;
    private long employeeId;
    private boolean isAdmin;
    private String senderName;
    private final Handler pollHandler = new Handler(Looper.getMainLooper());
    private View chatRoot;
    private View messageComposer;
    private boolean isRecording = false;
    private MediaRecorder mediaRecorder;
    private File voiceTempFile;

    private final ActivityResultLauncher<String> pickImage = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> { if (uri != null) uploadMedia(uri, "IMAGE"); }
    );
    private final ActivityResultLauncher<String> pickAudio = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> { if (uri != null) uploadMedia(uri, "AUDIO"); }
    );
    private final ActivityResultLauncher<String> requestAudioPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            granted -> {
                if (granted) startVoiceRecording();
                else Toast.makeText(this, "Microphone permission is required", Toast.LENGTH_SHORT).show();
            }
    );

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        apiService = ApiClient.getRetrofitInstance().create(ApiService.class);
        PreferencesManager prefs = new PreferencesManager(this);
        businessId = getIntent().getLongExtra("business_id", prefs.getBusinessId());
        employeeId = getIntent().getLongExtra("employee_id", prefs.getSubshopEmployeeId());
        isAdmin = getIntent().getBooleanExtra("is_admin", false);
        senderName = isAdmin ? "Owner" : (prefs.getSubshopEmployeeName() == null ? "Subshop" : prefs.getSubshopEmployeeName());

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            String title = isAdmin ? getIntent().getStringExtra("employee_name") : "Main Business";
            getSupportActionBar().setTitle(title == null ? "Messages" : title);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        rvMessages = findViewById(R.id.rvMessages);
        etMessage = findViewById(R.id.etMessage);
        btnSend = findViewById(R.id.btnSend);
        btnImage = findViewById(R.id.btnImage);
        btnAudio = findViewById(R.id.btnAudio);
        chatRoot = findViewById(R.id.chatRoot);
        messageComposer = findViewById(R.id.messageComposer);

        rvMessages.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MessagesAdapter();
        rvMessages.setAdapter(adapter);

        btnSend.setOnClickListener(v -> sendText());
        btnImage.setOnClickListener(v -> pickImage.launch("image/*"));
        btnAudio.setOnClickListener(v -> onVoiceButtonPressed());

        int rootPaddingLeft = chatRoot.getPaddingLeft();
        int rootPaddingTop = chatRoot.getPaddingTop();
        int rootPaddingRight = chatRoot.getPaddingRight();
        int rootPaddingBottom = chatRoot.getPaddingBottom();
        int composerPaddingBottom = messageComposer.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(chatRoot, (v, insets) -> {
            int imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            androidx.core.graphics.Insets safe = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            int navBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
            chatRoot.setPadding(rootPaddingLeft + safe.left, rootPaddingTop + safe.top,
                    rootPaddingRight + safe.right, rootPaddingBottom);
            messageComposer.setPadding(
                    messageComposer.getPaddingLeft(),
                    messageComposer.getPaddingTop(),
                    messageComposer.getPaddingRight(),
                    composerPaddingBottom + Math.max(8, Math.max(imeBottom, navBottom))
            );
            return insets;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        markReadForCurrentSide();
        loadMessages();
        pollHandler.postDelayed(pollTask, 3000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        pollHandler.removeCallbacks(pollTask);
        if (isRecording) {
            stopVoiceRecording(false);
        }
    }

    private final Runnable pollTask = new Runnable() {
        @Override
        public void run() {
            loadMessages();
            pollHandler.postDelayed(this, 3000);
        }
    };

    private void loadMessages() {
        apiService.getEmployeeMessages(businessId, employeeId).enqueue(new Callback<List<SubshopMessage>>() {
            @Override
            public void onResponse(Call<List<SubshopMessage>> call, Response<List<SubshopMessage>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    messages.clear();
                    List<SubshopMessage> incoming = response.body();
                    for (int i = incoming.size() - 1; i >= 0; i--) messages.add(incoming.get(i));
                    adapter.notifyDataSetChanged();
                    if (!messages.isEmpty()) rvMessages.scrollToPosition(messages.size() - 1);
                }
            }

            @Override
            public void onFailure(Call<List<SubshopMessage>> call, Throwable t) {
            }
        });
    }

    private void sendText() {
        String text = etMessage.getText() == null ? "" : etMessage.getText().toString().trim();
        if (TextUtils.isEmpty(text)) return;
        SubshopMessage m = new SubshopMessage();
        m.setBusinessId(businessId);
        m.setEmployeeId(employeeId);
        m.setSenderName(senderName);
        m.setSenderRole(isAdmin ? "OWNER" : "SUBSHOP");
        m.setMessageType("TEXT");
        m.setMessageText(text);
        apiService.sendSubshopMessage(m).enqueue(new Callback<SubshopMessage>() {
            @Override
            public void onResponse(Call<SubshopMessage> call, Response<SubshopMessage> response) {
                etMessage.setText("");
                loadMessages();
            }

            @Override
            public void onFailure(Call<SubshopMessage> call, Throwable t) {
                Toast.makeText(ChatActivity.this, "Failed to send message", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void uploadMedia(Uri uri, String type) {
        try {
            File file = copyUriToTempFile(uri, type.equals("IMAGE") ? "chat_image" : "chat_audio");
            if (file == null) return;
            String mime = getContentResolver().getType(uri);
            if (mime == null) mime = type.equals("IMAGE") ? "image/*" : "audio/*";
            RequestBody fileBody = RequestBody.create(file, MediaType.parse(mime));
            MultipartBody.Part part = MultipartBody.Part.createFormData("file", file.getName(), fileBody);
            apiService.uploadSubshopMessage(
                    textBody(String.valueOf(businessId)),
                    textBody(String.valueOf(employeeId)),
                    textBody(senderName),
                    textBody(isAdmin ? "OWNER" : "SUBSHOP"),
                    textBody(type),
                    textBody(""),
                    part
            ).enqueue(new Callback<SubshopMessage>() {
                @Override
                public void onResponse(Call<SubshopMessage> call, Response<SubshopMessage> response) {
                    loadMessages();
                }

                @Override
                public void onFailure(Call<SubshopMessage> call, Throwable t) {
                    Toast.makeText(ChatActivity.this, "Upload failed", Toast.LENGTH_SHORT).show();
                }
            });
        } catch (Exception e) {
            Toast.makeText(this, "Failed to attach file", Toast.LENGTH_SHORT).show();
        }
    }

    private void onVoiceButtonPressed() {
        if (isRecording) {
            stopVoiceRecording(true);
            return;
        }
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestAudioPermission.launch(android.Manifest.permission.RECORD_AUDIO);
            return;
        }
        startVoiceRecording();
    }

    private void startVoiceRecording() {
        try {
            voiceTempFile = File.createTempFile("voice_note_", ".m4a", getCacheDir());
            mediaRecorder = new MediaRecorder();
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            mediaRecorder.setOutputFile(voiceTempFile.getAbsolutePath());
            mediaRecorder.prepare();
            mediaRecorder.start();
            isRecording = true;
            btnAudio.setImageResource(android.R.drawable.presence_audio_online);
            Toast.makeText(this, "Recording... tap again to stop", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            isRecording = false;
            releaseRecorder();
            Toast.makeText(this, "Unable to start recording", Toast.LENGTH_SHORT).show();
        }
    }

    private void stopVoiceRecording(boolean upload) {
        try {
            if (mediaRecorder != null) mediaRecorder.stop();
        } catch (Exception ignored) {
        } finally {
            releaseRecorder();
            isRecording = false;
            btnAudio.setImageResource(android.R.drawable.ic_btn_speak_now);
        }
        if (upload && voiceTempFile != null && voiceTempFile.exists()) {
            uploadAudioFile(voiceTempFile);
        }
    }

    private void uploadAudioFile(File file) {
        String mime = "audio/mp4";
        RequestBody fileBody = RequestBody.create(file, MediaType.parse(mime));
        MultipartBody.Part part = MultipartBody.Part.createFormData("file", file.getName(), fileBody);
        apiService.uploadSubshopMessage(
                textBody(String.valueOf(businessId)),
                textBody(String.valueOf(employeeId)),
                textBody(senderName),
                textBody(isAdmin ? "OWNER" : "SUBSHOP"),
                textBody("AUDIO"),
                textBody(""),
                part
        ).enqueue(new Callback<SubshopMessage>() {
            @Override
            public void onResponse(Call<SubshopMessage> call, Response<SubshopMessage> response) {
                loadMessages();
            }

            @Override
            public void onFailure(Call<SubshopMessage> call, Throwable t) {
                Toast.makeText(ChatActivity.this, "Voice note upload failed", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void releaseRecorder() {
        if (mediaRecorder != null) {
            try {
                mediaRecorder.release();
            } catch (Exception ignored) {
            }
            mediaRecorder = null;
        }
    }

    private RequestBody textBody(String value) {
        return RequestBody.create(value == null ? "" : value, MediaType.parse("text/plain"));
    }

    private File copyUriToTempFile(Uri uri, String prefix) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) return null;
            File file = File.createTempFile(prefix, ".bin", getCacheDir());
            try (FileOutputStream out = new FileOutputStream(file)) {
                byte[] buffer = new byte[8192];
                int len;
                while ((len = in.read(buffer)) != -1) out.write(buffer, 0, len);
            }
            return file;
        } catch (Exception e) {
            return null;
        }
    }

    private void markReadForCurrentSide() {
        if (isAdmin) {
            apiService.markAllMessagesRead(businessId).enqueue(new EmptyMapCallback());
        } else {
            apiService.markAllEmployeeMessagesRead(businessId, employeeId).enqueue(new EmptyMapCallback());
        }
    }

    class EmptyMapCallback implements Callback<Map<String, String>> {
        @Override
        public void onResponse(Call<Map<String, String>> call, Response<Map<String, String>> response) {}
        @Override
        public void onFailure(Call<Map<String, String>> call, Throwable t) {}
    }

    class MessagesAdapter extends RecyclerView.Adapter<MessagesAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull android.view.ViewGroup parent, int viewType) {
            View v = getLayoutInflater().inflate(R.layout.item_chat_message, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            SubshopMessage m = messages.get(position);
            boolean mine = isAdmin ? "OWNER".equalsIgnoreCase(m.getSenderRole()) : !"OWNER".equalsIgnoreCase(m.getSenderRole());
            holder.container.setBackgroundResource(mine ? R.drawable.bg_message_outgoing : R.drawable.bg_message_incoming);
            holder.root.setTextAlignment(mine ? View.TEXT_ALIGNMENT_TEXT_END : View.TEXT_ALIGNMENT_TEXT_START);
            holder.tvSender.setText(m.getSenderName() == null ? "" : m.getSenderName());
            holder.tvText.setVisibility(View.GONE);
            holder.ivImage.setVisibility(View.GONE);
            holder.btnPlayAudio.setVisibility(View.GONE);

            String type = m.getMessageType() == null ? "TEXT" : m.getMessageType().toUpperCase(Locale.ROOT);
            String mediaUrl = m.getMediaUrl();
            if ("IMAGE".equals(type) && mediaUrl != null && !mediaUrl.isEmpty()) {
                holder.ivImage.setVisibility(View.VISIBLE);
                Glide.with(ChatActivity.this).load(toAbsoluteUrl(mediaUrl)).into(holder.ivImage);
                holder.ivImage.setOnClickListener(v -> {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(toAbsoluteUrl(mediaUrl))));
                });
            } else if ("AUDIO".equals(type) && mediaUrl != null && !mediaUrl.isEmpty()) {
                holder.btnPlayAudio.setVisibility(View.VISIBLE);
                holder.btnPlayAudio.setOnClickListener(v -> {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(toAbsoluteUrl(mediaUrl)));
                    startActivity(intent);
                });
            } else {
                holder.tvText.setVisibility(View.VISIBLE);
                holder.tvText.setText(m.getMessageText() == null ? "" : m.getMessageText());
            }
        }

        @Override
        public int getItemCount() { return messages.size(); }

        class VH extends RecyclerView.ViewHolder {
            View container;
            TextView root, tvSender, tvText;
            ImageView ivImage;
            ImageButton btnPlayAudio;
            VH(@NonNull View itemView) {
                super(itemView);
                container = itemView.findViewById(R.id.messageBubble);
                root = itemView.findViewById(R.id.tvMessageRootAlign);
                tvSender = itemView.findViewById(R.id.tvSender);
                tvText = itemView.findViewById(R.id.tvText);
                ivImage = itemView.findViewById(R.id.ivImage);
                btnPlayAudio = itemView.findViewById(R.id.btnPlayAudio);
            }
        }
    }

    private String toAbsoluteUrl(String url) {
        if (url.startsWith("http://") || url.startsWith("https://")) return url;
        String base = com.example.sbms.BuildConfig.API_BASE_URL;
        if (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        return base + (url.startsWith("/") ? url : "/" + url);
    }
}

