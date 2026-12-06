package com.avaroom.app.data.remote;

import android.content.Context;

import com.avaroom.app.BuildConfig;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.AuthResponse;
import com.avaroom.app.utils.TokenManager;

import java.util.Collections;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class RetrofitClient {
    private static final String BASE_URL = BuildConfig.BASE_URL;
    private static Retrofit retrofit = null;
    private static OkHttpClient httpClient = null;
    private static Context appContext = null;

    public static void init(Context context) {
        if (context != null) {
            appContext = context.getApplicationContext();
        }
    }

    public static OkHttpClient getHttpClient() {
        if (httpClient == null) {
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(BuildConfig.DEBUG ? HttpLoggingInterceptor.Level.BODY : HttpLoggingInterceptor.Level.NONE);

            httpClient = new OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(30, TimeUnit.SECONDS)
                    .writeTimeout(30, TimeUnit.SECONDS)
                    .authenticator((route, response) -> refreshTokenOn401(response))
                    .addInterceptor(logging)
                    .build();
        }
        return httpClient;
    }

    private static Request refreshTokenOn401(okhttp3.Response response) {
        if (appContext == null || response.priorResponse() != null) return null;
        String url = response.request().url().toString();
        if (!url.startsWith(BASE_URL)
                || url.contains("api/auth/refresh-token")
                || url.contains("api/auth/login")) {
            return null;
        }
        String authHeader = response.request().header("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) return null;

        synchronized (RetrofitClient.class) {
            String latestToken = TokenManager.getAccessToken(appContext);
            if (latestToken != null && !("Bearer " + latestToken).equals(authHeader)) {
                return response.request().newBuilder()
                        .header("Authorization", "Bearer " + latestToken)
                        .build();
            }

            String refreshToken = TokenManager.getRefreshToken(appContext);
            if (refreshToken == null || refreshToken.isEmpty()) {
                forceLogoutAndRedirect();
                return null;
            }

            try {
                retrofit2.Response<ApiResponse<AuthResponse.TokenData>> refreshRes = getApiService()
                        .refreshToken(Collections.singletonMap("refresh_token", refreshToken))
                        .execute();
                if (refreshRes.isSuccessful() && refreshRes.body() != null && refreshRes.body().getData() != null) {
                    String newToken = refreshRes.body().getData().getAccessToken();
                    if (newToken != null && !newToken.isEmpty()) {
                        TokenManager.updateAccessToken(appContext, newToken);
                        return response.request().newBuilder()
                                .header("Authorization", "Bearer " + newToken)
                                .build();
                    }
                }
            } catch (Exception ignored) {
            }

            forceLogoutAndRedirect();
            return null;
        }
    }

    private static void forceLogoutAndRedirect() {
        if (appContext == null) return;
        TokenManager.clearSession(appContext);
        new android.os.Handler(android.os.Looper.getMainLooper())
                .post(() -> TokenManager.redirectToLogin(appContext));
    }

    public static ApiService getApiService() {
        if (retrofit == null) {
            retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .client(getHttpClient())
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit.create(ApiService.class);
    }
}
