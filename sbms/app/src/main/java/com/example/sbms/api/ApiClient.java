package com.example.sbms.api;

import android.os.Build;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class ApiClient {
    private static Retrofit retrofit = null;

    // Dynamically get base URL depending on emulator or real device
    private static String getBaseUrl() {
        boolean isEmulator = Build.FINGERPRINT.contains("generic")
                || Build.MODEL.contains("Emulator")
                || Build.MODEL.contains("Android SDK built for x86");

        if (isEmulator) {
            // Emulator connects to host PC using special alias
            return "http://10.0.2.2:8080/";
        } else {
            // Real device connects directly to PC's local IP
            return "https://regrettable-wynter-stenographical.ngrok-free.dev/";
        }
    }


    public static Retrofit getRetrofitInstance() {
        if (retrofit == null) {
            retrofit = new Retrofit.Builder()
                    .baseUrl(getBaseUrl())
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit;
    }
}
