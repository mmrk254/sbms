package com.example.sbms;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class ChatbotActivity extends AppCompatActivity {

	private Toolbar toolbar;
	private ScrollView scrollView;
	private LinearLayout chatContainer;
	private EditText inputMessage;
	private ImageButton btnSend;
	private ProgressBar progressBar;

	private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
	private OkHttpClient client;

	// ✅ API Base URL
	private static final String API_BASE_URL = ApiConfig.getBaseUrl();

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_chatbot);

		Toast.makeText(this, "Using server: " + API_BASE_URL, Toast.LENGTH_SHORT).show();

		// Initialize OkHttp client with timeouts
		client = new OkHttpClient.Builder()
				.connectTimeout(30, TimeUnit.SECONDS)
				.readTimeout(30, TimeUnit.SECONDS)
				.writeTimeout(30, TimeUnit.SECONDS)
				.build();

		toolbar = findViewById(R.id.toolbar);
		setSupportActionBar(toolbar);
		if (getSupportActionBar() != null) {
			getSupportActionBar().setTitle("SBMS AI");
			getSupportActionBar().setDisplayHomeAsUpEnabled(true);
		}
		toolbar.setNavigationOnClickListener(v -> finish());

		scrollView = findViewById(R.id.scrollView);
		chatContainer = findViewById(R.id.chatContainer);
		inputMessage = findViewById(R.id.inputMessage);
		btnSend = findViewById(R.id.btnSend);
		progressBar = findViewById(R.id.progressBar);

		addSystemMessage("Hi! I'm your SBMS AI assistant. I can help with:\n\n" +
				"📊 Sales analysis and reports\n" +
				"📦 Inventory management\n" +
				"👥 Customer insights\n" +
				"📈 Data visualization\n\n" +
				"Try: 'Show today's sales' or 'Draw weekly sales graph'");

		btnSend.setOnClickListener(v -> sendMessage());

		// Test connection on startup
		testConnection();
	}

	private void sendMessage() {
		String text = inputMessage.getText().toString().trim();
		if (text.isEmpty()) return;

		addUserMessage(text);
		inputMessage.setText("");
		showProgress(true);

		sendToBackend(text);
	}

	private void sendToBackend(String message) {
		try {
			JSONObject json = new JSONObject();
			json.put("message", message);

			RequestBody body = RequestBody.create(json.toString(), JSON);
			Request request = new Request.Builder()
					.url(API_BASE_URL + "/api/chat")
					.post(body)
					.build();

			client.newCall(request).enqueue(new Callback() {
				@Override
				public void onFailure(Call call, IOException e) {
					runOnUiThread(() -> {
						showProgress(false);
						addBotMessage("❌ Connection error. Please check:\n\n" +
								"1. Python backend is running\n" +
								"2. Server IP is correct: " + API_BASE_URL + "\n" +
								"3. Both devices are on the same hotspot\n\n" +
								"Error: " + e.getMessage());
						scrollToBottom();
					});
				}

				@Override
				public void onResponse(Call call, Response response) throws IOException {
					final String responseBody = response.body().string();

					runOnUiThread(() -> {
						showProgress(false);
						try {
							JSONObject jsonResponse = new JSONObject(responseBody);

							if (jsonResponse.getBoolean("success")) {
								String botReply = jsonResponse.getString("response");
								addBotMessage(botReply);

								if (jsonResponse.has("chart") && !jsonResponse.isNull("chart")) {
									String chartBase64 = jsonResponse.getString("chart");
									addChartMessage(chartBase64);
								}
							} else {
								String error = jsonResponse.optString("error", "Unknown error");
								addBotMessage("❌ Error: " + error);
							}
						} catch (JSONException e) {
							addBotMessage("❌ Failed to parse response: " + e.getMessage());
						}
						scrollToBottom();
					});
				}
			});

		} catch (JSONException e) {
			showProgress(false);
			addBotMessage("❌ Failed to create request: " + e.getMessage());
			scrollToBottom();
		}
	}

	private void testConnection() {
		Request request = new Request.Builder()
				.url(API_BASE_URL + "/api/health")
				.build();

		client.newCall(request).enqueue(new Callback() {
			@Override
			public void onFailure(Call call, IOException e) {
				runOnUiThread(() ->
						Toast.makeText(ChatbotActivity.this,
								"⚠️ Cannot connect to backend. Check if the server is running.",
								Toast.LENGTH_LONG).show()
				);
			}

			@Override
			public void onResponse(Call call, Response response) throws IOException {
				if (response.isSuccessful()) {
					runOnUiThread(() ->
							Toast.makeText(ChatbotActivity.this,
									"✅ Connected to SBMS AI Backend",
									Toast.LENGTH_SHORT).show()
					);
				}
			}
		});
	}

	private void addUserMessage(String text) {
		View bubble = getLayoutInflater().inflate(R.layout.item_chat_user, chatContainer, false);
		TextView tv = bubble.findViewById(R.id.tvMessage);
		tv.setText(text);
		chatContainer.addView(bubble);
		scrollToBottom();
	}

	private void addBotMessage(String text) {
		View bubble = getLayoutInflater().inflate(R.layout.item_chat_bot, chatContainer, false);
		TextView tv = bubble.findViewById(R.id.tvMessage);
		tv.setText(text);
		chatContainer.addView(bubble);
		scrollToBottom();
	}

	private void addChartMessage(String base64Image) {
		View bubble = getLayoutInflater().inflate(R.layout.item_chat_chart, chatContainer, false);
		ImageView imageView = bubble.findViewById(R.id.ivChart);

		try {
			byte[] decodedString = Base64.decode(base64Image, Base64.DEFAULT);
			Bitmap decodedByte = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.length);
			imageView.setImageBitmap(decodedByte);
		} catch (Exception e) {
			Toast.makeText(this, "Failed to load chart", Toast.LENGTH_SHORT).show();
		}

		chatContainer.addView(bubble);
		scrollToBottom();
	}

	private void addSystemMessage(String text) {
		addBotMessage(text);
	}

	private void showProgress(boolean show) {
		if (progressBar != null) {
			progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
		}
		btnSend.setEnabled(!show);
	}

	private void scrollToBottom() {
		scrollView.post(() -> scrollView.fullScroll(View.FOCUS_DOWN));
	}

	@Override
	protected void onDestroy() {
		super.onDestroy();
		if (client != null) {
			client.dispatcher().executorService().shutdown();
			client.connectionPool().evictAll();
		}
	}

	// ✅ Top-level API Config class
	public static class ApiConfig {

		private static final String LOCAL_IP_EMULATOR = "http://10.0.2.2:5000";
		private static final String LOCAL_IP_REAL_DEVICE = "http://10.1.7.186:5000";

		public static String getBaseUrl() {
			if (android.os.Build.FINGERPRINT.contains("generic") ||
					android.os.Build.MODEL.contains("Emulator") ||
					android.os.Build.MODEL.contains("Android SDK built for x86")) {
				return LOCAL_IP_EMULATOR;
			} else {
				return LOCAL_IP_REAL_DEVICE;
			}
		}
	}
}
