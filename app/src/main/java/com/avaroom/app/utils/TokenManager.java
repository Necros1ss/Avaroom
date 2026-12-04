package com.avaroom.app.utils;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import com.avaroom.app.MainActivity;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.RetrofitClient;

import java.util.Collections;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TokenManager {
    // Phải dùng đúng tên pref và key này để tương thích với LoginFragment (origin/main)
    private static final String PREF_NAME = "AvaroomAuth";
    private static final String KEY_ACCESS_TOKEN = "ACCESS_TOKEN";
    private static final String KEY_REFRESH_TOKEN = "REFRESH_TOKEN";
    private static final String KEY_USER_ROLE = "USER_ROLE";
    private static final String KEY_USER_NAME = "USER_NAME";
    private static final String KEY_USER_EMAIL = "USER_EMAIL";

    private static SharedPreferences getPrefs(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    /**
     * Trả về "Bearer <token>" để dùng trực tiếp trong @Header("Authorization").
     * Trả về null nếu chưa đăng nhập.
     */
    public static String getToken(Context context) {
        String token = getAccessToken(context);
        if (token == null || token.isEmpty()) return null;
        return "Bearer " + token;
    }

    public static String getAccessToken(Context context) {
        return getPrefs(context).getString(KEY_ACCESS_TOKEN, null);
    }

    public static String getRefreshToken(Context context) {
        return getPrefs(context).getString(KEY_REFRESH_TOKEN, null);
    }

    public static String getUserRole(Context context) {
        return getPrefs(context).getString(KEY_USER_ROLE, null);
    }

    public static String getUserName(Context context) {
        return getPrefs(context).getString(KEY_USER_NAME, null);
    }

    public static String getUserEmail(Context context) {
        return getPrefs(context).getString(KEY_USER_EMAIL, null);
    }

    public static void updateUserProfile(Context context, String fullName, String email) {
        SharedPreferences.Editor editor = getPrefs(context).edit();
        if (fullName != null) editor.putString(KEY_USER_NAME, fullName);
        if (email != null) editor.putString(KEY_USER_EMAIL, email);
        editor.apply();
    }

    /**
     * Lưu session sau khi đăng nhập thành công.
     * Dùng cùng key với LoginFragment trên origin/main.
     */
    public static void saveSession(Context context, String accessToken,
                                   String refreshToken, String role) {
        saveSession(context, accessToken, refreshToken, role, null, null);
    }

    public static void saveSession(Context context, String accessToken,
                                   String refreshToken, String role,
                                   String fullName, String email) {
        SharedPreferences.Editor editor = getPrefs(context).edit()
                .putString(KEY_ACCESS_TOKEN, accessToken)
                .putString(KEY_REFRESH_TOKEN, refreshToken)
                .putString(KEY_USER_ROLE, role);
        if (fullName != null) editor.putString(KEY_USER_NAME, fullName);
        if (email != null) editor.putString(KEY_USER_EMAIL, email);
        editor.apply();
    }

    /** Cập nhật access token sau khi refresh thành công. */
    public static void updateAccessToken(Context context, String accessToken) {
        getPrefs(context).edit().putString(KEY_ACCESS_TOKEN, accessToken).apply();
    }

    /** Xóa toàn bộ session khi đăng xuất. */
    public static void clearSession(Context context) {
        getPrefs(context).edit().clear().apply();
    }

    /** Gọi API đăng xuất, xóa session cục bộ và quay về màn hình đăng nhập. */
    public static void logout(Activity activity) {
        String token = getToken(activity);
        String refreshToken = getRefreshToken(activity);
        if (token != null) {
            RetrofitClient.getApiService()
                    .logout(token, Collections.singletonMap("refresh_token", refreshToken != null ? refreshToken : ""))
                    .enqueue(new Callback<ApiResponse<Object>>() {
                        @Override public void onResponse(Call<ApiResponse<Object>> call, Response<ApiResponse<Object>> response) {}
                        @Override public void onFailure(Call<ApiResponse<Object>> call, Throwable t) {}
                    });
        }
        clearSession(activity);
        Intent intent = new Intent(activity, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
    }

    /** Kiểm tra user đã đăng nhập chưa (access token tồn tại và không rỗng). */
    public static boolean isLoggedIn(Context context) {
        String token = getAccessToken(context);
        return token != null && !token.isEmpty();
    }
}
