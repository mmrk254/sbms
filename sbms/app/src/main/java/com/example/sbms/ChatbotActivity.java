package com.example.sbms;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.animation.DecelerateInterpolator;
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
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.sbms.utils.PreferencesManager;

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
	private LinearLayout inputContainer;

	private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
	private OkHttpClient client;

	// Business ID for filtering data
	private long businessId;
	private long employeeId = -1L;
	private boolean subshopMode = false;

	// API Base URL
	private static final String API_BASE_URL = ApiConfig.getChatbotBaseUrl();

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_chatbot);

		// ✅ FIX: Handle keyboard insets manually (works with edge-to-edge / Material3 / Android 15)
		View rootView = findViewById(android.R.id.content);
		inputContainer = findViewById(R.id.inputContainer);

		ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, insets) -> {
			int imeHeight = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
			int navBarHeight = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;

			int bottomPadding = Math.max(imeHeight, navBarHeight);
			inputContainer.setPadding(
					inputContainer.getPaddingLeft(),
					inputContainer.getPaddingTop(),
					inputContainer.getPaddingRight(),
					bottomPadding
			);
			return insets;
		});

		PreferencesManager prefs = new PreferencesManager(this);
		businessId = getIntent().getLongExtra("business_id", prefs.getBusinessId());
		subshopMode = getIntent().getBooleanExtra("subshop_mode", prefs.isSubshopMode());
		employeeId = getIntent().getLongExtra("employee_id", subshopMode ? prefs.getSubshopEmployeeId() : -1L);

		if (businessId == -1) {
			Toast.makeText(this, "Error: Business ID not found. Please login again.", Toast.LENGTH_LONG).show();
			finish();
			return;
		}

		android.util.Log.d("ChatbotActivity", "Business ID: " + businessId);
		android.util.Log.d("ChatbotActivity", "Using server: " + API_BASE_URL);

		// Initialize OkHttp client with timeouts
		client = new OkHttpClient.Builder()
				.connectTimeout(30, TimeUnit.SECONDS)
				.readTimeout(30, TimeUnit.SECONDS)
				.writeTimeout(30, TimeUnit.SECONDS)
				.build();

		toolbar = findViewById(R.id.toolbar);
		setSupportActionBar(toolbar);
		if (getSupportActionBar() != null) {
			getSupportActionBar().setTitle("SBMS AI Assistant");
			getSupportActionBar().setDisplayHomeAsUpEnabled(true);
		}
		toolbar.setNavigationOnClickListener(v -> finish());

		scrollView = findViewById(R.id.scrollView);
		chatContainer = findViewById(R.id.chatContainer);
		inputMessage = findViewById(R.id.etInputMessage);
		btnSend = findViewById(R.id.btnSend);
		progressBar = findViewById(R.id.progressBar);

		String introMessage;
		if (subshopMode && employeeId > 0) {
			introMessage = "Hi! I'm your SBMS AI assistant for this subshop only. I can help with:\n\n" +
					"- Your sales analysis and trends\n" +
					"- Top products at this counter\n" +
					"- Customer activity for this subshop\n" +
					"- Subshop performance summaries\n\n" +
					"Try: 'Show my sales' or 'Financial summary'";
		} else {
			introMessage = "Hi! I'm your SBMS AI assistant. I can help with:\n\n" +
					"- Sales analysis and reports\n" +
					"- Inventory management\n" +
					"- Customer insights\n" +
					"- Financial summaries\n" +
					"- Data visualization\n\n" +
					"Try: 'Show today's sales' or 'Draw weekly sales graph'";
		}
		addSystemMessage(introMessage);

		btnSend.setOnClickListener(v -> sendMessage());

		// Send message when user presses "Send" on keyboard
		inputMessage.setOnEditorActionListener((v, actionId, event) -> {
			if (actionId == EditorInfo.IME_ACTION_SEND) {
				sendMessage();
				return true;
			}
			return false;
		});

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
			// In subshop mode, force query scope to that specific subshop.
			String scopedMessage = message;
			if (subshopMode && employeeId > 0) {
				scopedMessage = "[SUBSHOP_ONLY employee_id=" + employeeId + "] " + message;
			}
			json.put("message", scopedMessage);
			json.put("business_id", String.valueOf(businessId));
			if (subshopMode && employeeId > 0) {
				json.put("employee_id", String.valueOf(employeeId));
				json.put("subshop_mode", true);
			}

			android.util.Log.d("ChatbotActivity", "Sending request: " + json.toString());

			RequestBody body = RequestBody.create(json.toString(), JSON);
			Request request = new Request.Builder()
					.url(API_BASE_URL + "chat")
					.post(body)
					.build();

			client.newCall(request).enqueue(new Callback() {
				@Override
				public void onFailure(Call call, IOException e) {
					android.util.Log.e("ChatbotActivity", "Connection failed: " + e.getMessage());
					runOnUiThread(() -> {
						showProgress(false);
						addBotMessage("Connection error. Please check:\n\n" +
								"1. Spring backend is running on port 8080\n" +
								"2. Flask chatbot is running on port 5000\n" +
								"3. ngrok tunnel is active (single tunnel to 8080)\n" +
								"3. Internet connection is working\n\n" +
								"Server: " + API_BASE_URL + "\n" +
								"Error: " + e.getMessage());
						scrollToBottom();
					});
				}

				@Override
				public void onResponse(Call call, Response response) throws IOException {
					final String responseBody = response.body().string();
					final int responseCode = response.code();

					android.util.Log.d("ChatbotActivity", "Response code: " + responseCode);
					android.util.Log.d("ChatbotActivity", "Response body: " + responseBody);

					runOnUiThread(() -> {
						showProgress(false);

						if (!response.isSuccessful()) {
							addBotMessage("Server error (" + responseCode + "): " + responseBody);
							scrollToBottom();
							return;
						}

						try {
							JSONObject jsonResponse = new JSONObject(responseBody);

							if (jsonResponse.getBoolean("success")) {
								String botReply = jsonResponse.getString("response");
								addBotMessage(botReply);

								// Add chart if available
								if (jsonResponse.has("chart") && !jsonResponse.isNull("chart")) {
									String chartBase64 = jsonResponse.getString("chart");
									if (!chartBase64.isEmpty()) {
										addChartMessage(chartBase64);
									}
								}
							} else {
								String error = jsonResponse.optString("error", "Unknown error");
								addBotMessage("Error: " + error);
							}
						} catch (JSONException e) {
							android.util.Log.e("ChatbotActivity", "JSON parsing error: " + e.getMessage());
							addBotMessage("Failed to parse response: " + e.getMessage());
						}
						scrollToBottom();
					});
				}
			});

		} catch (JSONException e) {
			android.util.Log.e("ChatbotActivity", "JSON creation error: " + e.getMessage());
			showProgress(false);
			addBotMessage("Failed to create request: " + e.getMessage());
			scrollToBottom();
		}
	}

	private void testConnection() {
		android.util.Log.d("ChatbotActivity", "Testing connection to: " + API_BASE_URL + "health");

		Request request = new Request.Builder()
				.url(API_BASE_URL + "health")
				.build();

		client.newCall(request).enqueue(new Callback() {
			@Override
			public void onFailure(Call call, IOException e) {
				android.util.Log.e("ChatbotActivity", "Health check failed: " + e.getMessage());
				runOnUiThread(() ->
						Toast.makeText(ChatbotActivity.this,
								"Cannot connect to backend. Check if server is running.",
								Toast.LENGTH_LONG).show()
				);
			}

			@Override
			public void onResponse(Call call, Response response) throws IOException {
				final String body = response.body().string();
				android.util.Log.d("ChatbotActivity", "Health check response: " + body);

				if (response.isSuccessful()) {
					runOnUiThread(() ->
							Toast.makeText(ChatbotActivity.this,
									"Connected to SBMS AI Backend",
									Toast.LENGTH_SHORT).show()
					);
				} else {
					runOnUiThread(() ->
							Toast.makeText(ChatbotActivity.this,
									"Backend responded with error: " + response.code(),
									Toast.LENGTH_LONG).show()
					);
				}
			}
		});
	}

	private void addUserMessage(String text) {
		View bubble = getLayoutInflater().inflate(R.layout.item_chat_user, chatContainer, false);
		TextView tv = bubble.findViewById(R.id.tvMessage);
		tv.setText(text);
		tv.setTextIsSelectable(true);
		addAnimatedBubble(bubble);
		scrollToBottom();
	}

	private void addBotMessage(String text) {
		View bubble = getLayoutInflater().inflate(R.layout.item_chat_bot, chatContainer, false);
		TextView tv = bubble.findViewById(R.id.tvMessage);
		tv.setText(text);
		tv.setTextIsSelectable(true);
		addAnimatedBubble(bubble);
		scrollToBottom();
	}

	private void addChartMessage(String base64Image) {
		View bubble = getLayoutInflater().inflate(R.layout.item_chat_chart, chatContainer, false);
		ImageView imageView = bubble.findViewById(R.id.ivChart);

		try {
			byte[] decodedString = Base64.decode(base64Image, Base64.DEFAULT);
			Bitmap decodedByte = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.length);
			imageView.setImageBitmap(decodedByte);

			android.util.Log.d("ChatbotActivity", "Chart loaded successfully");
		} catch (Exception e) {
			android.util.Log.e("ChatbotActivity", "Failed to load chart: " + e.getMessage());
			Toast.makeText(this, "Failed to load chart", Toast.LENGTH_SHORT).show();
		}

		addAnimatedBubble(bubble);
		scrollToBottom();
	}

	private void addAnimatedBubble(View bubble) {
		bubble.setAlpha(0f);
		bubble.setTranslationY(24f);
		chatContainer.addView(bubble);
		bubble.animate()
				.alpha(1f)
				.translationY(0f)
				.setDuration(220)
				.setInterpolator(new DecelerateInterpolator())
				.start();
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
		}
	}

	/**
	 * API Configuration class
	 */
	public static class ApiConfig {

		private static final String AUTH_BASE_URL_EMULATOR = "http://10.0.2.2:8080/api/auth/";
		private static final String AUTH_BASE_URL_DEVICE = "https://regrettable-wynter-stenographical.ngrok-free.dev/api/auth/";

		private static final String CHATBOT_BASE_URL_EMULATOR = "http://10.0.2.2:8080/api/chatbot/";
		// Chatbot is proxied through Spring Boot now (single ngrok URL).
		private static final String CHATBOT_BASE_URL_DEVICE = "https://regrettable-wynter-stenographical.ngrok-free.dev/api/chatbot/";

		public static String getAuthBaseUrl() {
			return isEmulator() ? AUTH_BASE_URL_EMULATOR : AUTH_BASE_URL_DEVICE;
		}

		public static String getChatbotBaseUrl() {
			return isEmulator() ? CHATBOT_BASE_URL_EMULATOR : CHATBOT_BASE_URL_DEVICE;
		}

		private static boolean isEmulator() {
			return android.os.Build.FINGERPRINT.contains("generic")
					|| android.os.Build.MODEL.contains("Emulator")
					|| android.os.Build.MODEL.contains("Android SDK built for x86");
		}
	}
}
