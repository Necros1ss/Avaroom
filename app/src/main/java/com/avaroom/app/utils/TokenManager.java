package com.avaroom.app.utils;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Base64;

import com.avaroom.app.MainActivity;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.ChatSocketManager;
import com.avaroom.app.data.remote.RetrofitClient;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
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
    private static final String KEY_USER_ID = "USER_ID";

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

    /** Lấy user_id hiện tại từ prefs hoặc decode payload JWT access_token nếu chưa lưu sẵn. */
    public static long getUserId(Context context) {
        if (context == null) return -1L;
        SharedPreferences prefs = getPrefs(context);
        long savedId = prefs.getLong(KEY_USER_ID, -1L);
        if (savedId > 0) return savedId;

        String token = getAccessToken(context);
        if (token == null || token.isEmpty()) return -1L;
        try {
            String[] parts = token.split("\\.");
            if (parts.length >= 2) {
                byte[] decoded = Base64.decode(parts[1], Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
                JSONObject payload = new JSONObject(new String(decoded, StandardCharsets.UTF_8));
                long id = RoomActionHelper.parseLongId(payload.opt("id"));
                if (id > 0) {
                    prefs.edit().putLong(KEY_USER_ID, id).apply();
                    return id;
                }
            }
        } catch (Exception ignored) {}
        return -1L;
    }

    /**
     * Lưu session sau khi đăng nhập thành công.
     * Dùng cùng key với LoginFragment trên origin/main.
     */
    public static void saveSession(Context context, String accessToken,
                                   String refreshToken, String role) {
        saveSession(context, accessToken, refreshToken, role, null, null, -1L);
    }

    public static void saveSession(Context context, String accessToken,
                                   String refreshToken, String role,
                                   String fullName, String email) {
        saveSession(context, accessToken, refreshToken, role, fullName, email, -1L);
    }

    public static void saveSession(Context context, String accessToken,
                                   String refreshToken, String role,
                                   String fullName, String email, long userId) {
        SharedPreferences.Editor editor = getPrefs(context).edit()
                .putString(KEY_ACCESS_TOKEN, accessToken)
                .putString(KEY_REFRESH_TOKEN, refreshToken)
                .putString(KEY_USER_ROLE, role);
        if (fullName != null) editor.putString(KEY_USER_NAME, fullName);
        if (email != null) editor.putString(KEY_USER_EMAIL, email);
        if (userId > 0) editor.putLong(KEY_USER_ID, userId);
        editor.apply();
    }

    /** Cập nhật access token sau khi refresh thành công. */
    public static void updateAccessToken(Context context, String accessToken) {
        getPrefs(context).edit().putString(KEY_ACCESS_TOKEN, accessToken).apply();
        ChatSocketManager.getInstance().reconnectIfInitialized(context);
    }

    /** Cập nhật thông tin hồ sơ cơ bản lưu cục bộ. */
    public static void updateUserProfile(Context context, String fullName, String email) {
        SharedPreferences.Editor editor = getPrefs(context).edit();
        if (fullName != null) editor.putString(KEY_USER_NAME, fullName);
        if (email != null) editor.putString(KEY_USER_EMAIL, email);
        editor.apply();
    }

    /** Xóa toàn bộ session khi đăng xuất. */
    public static void clearSession(Context context) {
        ChatSocketManager.getInstance().disconnect();
        getPrefs(context).edit().clear().apply();
    }

    /** Gọi API đăng xuất, ngắt Socket.IO, xóa session cục bộ và quay về màn hình đăng nhập. */
    public static void logout(Activity activity) {
        ChatSocketManager.getInstance().disconnect();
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

    /** Kiểm tra đã đăng nhập đúng role; nếu không thì đưa về MainActivity. */
    public static boolean requireRole(Activity activity, String expectedRole) {
        if (isLoggedIn(activity) && expectedRole.equalsIgnoreCase(getUserRole(activity))) {
            return true;
        }
        redirectToLogin(activity);
        activity.finish();
        return false;
    }

    /** Đưa người dùng về MainActivity với task mới (dùng khi 401 hoặc sai role). */
    public static void redirectToLogin(Context context) {
        if (context == null) return;
        Intent intent = new Intent(context, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        context.startActivity(intent);
    }
}
