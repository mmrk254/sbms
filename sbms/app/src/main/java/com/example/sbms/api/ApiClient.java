package com.example.sbms.api;

import com.example.sbms.BuildConfig;
import com.example.sbms.utils.SecureTokenStore;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import java.util.concurrent.TimeUnit;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class ApiClient {
    private static Retrofit retrofit;
    private static Retrofit authRetrofit;

    private ApiClient() {}

    private static String getBaseUrl() {
        String url = BuildConfig.API_BASE_URL;
        if (url == null || url.isBlank() || !url.endsWith("/")) {
            throw new IllegalStateException("Configure SBMS_API_BASE_URL with a trailing slash before building the app");
        }
        return url;
    }

    private static OkHttpClient createHttpClient() {
        return new OkHttpClient.Builder()
                .addInterceptor(chain -> {
                    Request original = chain.request();
                    String token = SecureTokenStore.getToken("subshop");
                    if (token == null || token.isBlank()) token = SecureTokenStore.getToken("owner");
                    Request.Builder request = original.newBuilder();
                    if (token != null && !token.isBlank()) {
                        request.header("Authorization", "Bearer " + token);
                    }
                    return chain.proceed(request.build());
                })
                // Render's free demo instance sleeps after 15 minutes without traffic.
                // Give the cold start enough time to wake before Retrofit reports failure.
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(100, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .callTimeout(120, TimeUnit.SECONDS)
                .build();
    }

    public static synchronized Retrofit getRetrofitInstance() {
        if (retrofit == null) {
            retrofit = new Retrofit.Builder()
                    .baseUrl(getBaseUrl())
                    .client(createHttpClient())
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit;
    }

    public static synchronized Retrofit getAuthRetrofitInstance() {
        if (authRetrofit == null) {
            authRetrofit = new Retrofit.Builder()
                    .baseUrl(getBaseUrl() + "api/auth/")
                    // Authentication requests must not inherit a possibly expired saved session.
                    .client(new OkHttpClient.Builder()
                            .connectTimeout(30, TimeUnit.SECONDS)
                            .readTimeout(100, TimeUnit.SECONDS)
                            .writeTimeout(30, TimeUnit.SECONDS)
                            .callTimeout(120, TimeUnit.SECONDS)
                            .build())
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return authRetrofit;
    }
}
