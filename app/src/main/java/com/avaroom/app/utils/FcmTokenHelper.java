package com.avaroom.app.utils;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class FcmTokenHelper {

    private FcmTokenHelper() {}

    public static void syncToken(@Nullable Context context) {
        if (context == null) return;
        Context appCtx = context.getApplicationContext();
        if (TokenManager.getToken(appCtx) == null) return;
        try {
            if (FirebaseApp.getApps(appCtx).isEmpty()) return;
            FirebaseMessaging.getInstance().getToken().addOnSuccessListener(fcmToken -> {
                if (fcmToken != null && !fcmToken.trim().isEmpty()) {
                    registerTokenWithServer(appCtx, fcmToken.trim());
                }
            });
        } catch (Exception ignored) {
            // Firebase chưa được cấu hình (thiếu google-services.json)
        }
    }

    public static void registerTokenWithServer(@Nullable Context context, @NonNull String fcmToken) {
        if (context == null || fcmToken.trim().isEmpty()) return;
        Context appCtx = context.getApplicationContext();
        String bearer = TokenManager.getToken(appCtx);
        if (bearer == null || bearer.isEmpty()) return;

        Map<String, String> body = new HashMap<>();
        body.put("fcm_token", fcmToken.trim());
        body.put("platform", "ANDROID");

        RetrofitClient.getApiService().registerDeviceToken(bearer, body)
                .enqueue(new Callback<ApiResponse<Object>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Object>> call,
                                           @NonNull Response<ApiResponse<Object>> response) {}

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Object>> call, @NonNull Throwable t) {}
                });
    }
}
