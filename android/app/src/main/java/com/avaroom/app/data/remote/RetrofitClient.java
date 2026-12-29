package com.avaroom.app.data.remote;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;

import com.avaroom.app.BuildConfig;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.AuthResponse;
import com.avaroom.app.utils.TokenManager;

import java.io.IOException;
import java.util.Collections;
import java.util.concurrent.TimeUnit;

import okhttp3.Authenticator;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class RetrofitClient {
    private static final String BASE_URL = BuildConfig.BASE_URL;
    private static volatile Retrofit retrofit = null;
    private static volatile OkHttpClient httpClient = null;
    private static Context appContext = null;

    public interface TokenStore {
        @Nullable String getAccessToken();
        @Nullable String getRefreshToken();
        void saveTokens(String accessToken, @Nullable String refreshToken);
        void clearSession();
    }

    public static void init(Context context) {
        if (context != null) {
            appContext = context.getApplicationContext();
        }
    }

    public static String resolveMediaUrl(@Nullable String url) {
        if (url == null) return null;
        String trimmed = url.trim();
        if (trimmed.isEmpty()) return trimmed;
        if (trimmed.startsWith("/")) {
            String base = BASE_URL.endsWith("/") ? BASE_URL.substring(0, BASE_URL.length() - 1) : BASE_URL;
            return base + trimmed;
        }
        return trimmed;
    }

    public static OkHttpClient getHttpClient() {
        if (httpClient == null) {
            synchronized (RetrofitClient.class) {
                if (httpClient == null) {
                    HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
                    logging.setLevel(BuildConfig.DEBUG ? HttpLoggingInterceptor.Level.BODY : HttpLoggingInterceptor.Level.NONE);

                    httpClient = new OkHttpClient.Builder()
                            .connectTimeout(15, TimeUnit.SECONDS)
                            .readTimeout(30, TimeUnit.SECONDS)
                            .writeTimeout(30, TimeUnit.SECONDS)
                            .authenticator(createDefaultAuthenticator())
                            .addInterceptor(logging)
                            .build();
                }
            }
        }
        return httpClient;
    }

    private static Authenticator createDefaultAuthenticator() {
        TokenStore store = new TokenStore() {
            @Override
            public String getAccessToken() {
                return appContext != null ? TokenManager.getAccessToken(appContext) : null;
            }

            @Override
            public String getRefreshToken() {
                return appContext != null ? TokenManager.getRefreshToken(appContext) : null;
            }

            @Override
            public void saveTokens(String accessToken, @Nullable String refreshToken) {
                if (appContext != null) {
                    TokenManager.updateTokens(appContext, accessToken, refreshToken);
                }
            }

            @Override
            public void clearSession() {
                if (appContext != null) {
                    TokenManager.clearSession(appContext);
                }
            }
        };
        return createAuthenticator(BASE_URL, store, null, RetrofitClient::dispatchRedirectToLogin);
    }

    public static Authenticator createAuthenticator(
            String baseUrl,
            TokenStore store,
            @Nullable ApiService refreshApi,
            Runnable onForceLogout
    ) {
        return (route, response) -> {
            if (response.priorResponse() != null) return null;
            String url = response.request().url().toString();
            if (!url.startsWith(baseUrl)
                    || url.contains("api/auth/refresh-token")
                    || url.contains("api/auth/login")
                    || url.contains("api/auth/change-password")) {
                return null;
            }
            String authHeader = response.request().header("Authorization");
            if (authHeader == null || !authHeader.startsWith("Bearer ")) return null;

            synchronized (RetrofitClient.class) {
                String latestToken = store.getAccessToken();
                if (latestToken != null && !latestToken.isEmpty() && !("Bearer " + latestToken).equals(authHeader)) {
                    return response.request().newBuilder()
                            .header("Authorization", "Bearer " + latestToken)
                            .build();
                }

                String newToken = performTokenRefresh(store, refreshApi != null ? refreshApi : getApiService(), onForceLogout);
                if (newToken != null && !newToken.isEmpty()) {
                    return response.request().newBuilder()
                            .header("Authorization", "Bearer " + newToken)
                            .build();
                }
                return null;
            }
        };
    }

    /** Làm mới access_token đồng bộ (dùng chung cho OkHttp Authenticator và ChatSocketManager). */
    @Nullable
    public static String refreshTokensSynchronously() {
        if (appContext == null) return null;
        TokenStore store = new TokenStore() {
            @Override public String getAccessToken() { return TokenManager.getAccessToken(appContext); }
            @Override public String getRefreshToken() { return TokenManager.getRefreshToken(appContext); }
            @Override public void saveTokens(String access, @Nullable String refresh) { TokenManager.updateTokens(appContext, access, refresh); }
            @Override public void clearSession() { TokenManager.clearSession(appContext); }
        };
        synchronized (RetrofitClient.class) {
            return performTokenRefresh(store, getApiService(), RetrofitClient::dispatchRedirectToLogin);
        }
    }

    @Nullable
    private static String performTokenRefresh(TokenStore store, ApiService api, Runnable onForceLogout) {
        String latestAccess = store.getAccessToken();
        String refreshToken = store.getRefreshToken();
        if (refreshToken == null || refreshToken.isEmpty()) {
            // Chỉ ép đăng xuất nếu session chưa bị thread khác xóa trước đó
            if (latestAccess != null && !latestAccess.isEmpty()) {
                store.clearSession();
                if (onForceLogout != null) onForceLogout.run();
            }
            return null;
        }

        try {
            retrofit2.Response<ApiResponse<AuthResponse.TokenData>> refreshRes = api
                    .refreshToken(Collections.singletonMap("refresh_token", refreshToken))
                    .execute();

            if (refreshRes.isSuccessful() && refreshRes.body() != null && refreshRes.body().getData() != null) {
                AuthResponse.TokenData tokenData = refreshRes.body().getData();
                String newAccess = tokenData.getAccessToken();
                String newRefresh = tokenData.getRefreshToken();
                if (newAccess != null && !newAccess.isEmpty()) {
                    store.saveTokens(newAccess, newRefresh);
                    return newAccess;
                }
            }

            int code = refreshRes.code();
            if (code == 401 || refreshRes.isSuccessful() || (code == 403 && isAccountLockedError(refreshRes))) {
                store.clearSession();
                if (onForceLogout != null) onForceLogout.run();
            }
            return null;
        } catch (IOException ioEx) {
            // Không logout khi lỗi mạng tạm thời
            return null;
        } catch (Exception ex) {
            return null;
        }
    }

    private static boolean isAccountLockedError(retrofit2.Response<?> response) {
        try {
            if (response.errorBody() == null) return false;
            String body = response.errorBody().string();
            if (body == null || body.isEmpty()) return false;
            String upper = body.toUpperCase(java.util.Locale.ROOT);
            return upper.contains("ACCOUNT_LOCKED")
                    || upper.contains("ACCOUNT_SUSPENDED")
                    || upper.contains("BANNED")
                    || upper.contains("SUSPENDED")
                    || body.toLowerCase(java.util.Locale.ROOT).contains("bị khóa")
                    || body.toLowerCase(java.util.Locale.ROOT).contains("bị đình chỉ");
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void dispatchRedirectToLogin() {
        if (appContext == null) return;
        new Handler(Looper.getMainLooper())
                .post(() -> TokenManager.redirectToLogin(appContext));
    }

    public static ApiService getApiService() {
        if (retrofit == null) {
            synchronized (RetrofitClient.class) {
                if (retrofit == null) {
                    retrofit = new Retrofit.Builder()
                            .baseUrl(BASE_URL)
                            .client(getHttpClient())
                            .addConverterFactory(GsonConverterFactory.create())
                            .build();
                }
            }
        }
        return retrofit.create(ApiService.class);
    }
}
