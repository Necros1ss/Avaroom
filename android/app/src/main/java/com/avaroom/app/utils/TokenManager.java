package com.avaroom.app.utils;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Base64;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

import com.avaroom.app.BuildConfig;
import com.avaroom.app.MainActivity;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.ChatSocketManager;
import com.avaroom.app.data.remote.RetrofitClient;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TokenManager {
    private static final String LEGACY_PREF_NAME = "AvaroomAuth";
    private static final String SECURE_PREF_NAME = "AvaroomAuthSecure";
    private static final String KEY_ACCESS_TOKEN = "ACCESS_TOKEN";
    private static final String KEY_REFRESH_TOKEN = "REFRESH_TOKEN";
    private static final String KEY_USER_ROLE = "USER_ROLE";
    private static final String KEY_USER_NAME = "USER_NAME";
    private static final String KEY_USER_EMAIL = "USER_EMAIL";
    private static final String KEY_USER_ID = "USER_ID";
    private static final String KEY_REQUIRES_EKYC = "REQUIRES_EKYC";

    private static volatile SharedPreferences cachedPrefs;

    private static SharedPreferences getPrefs(Context context) {
        if (cachedPrefs != null) return cachedPrefs;
        synchronized (TokenManager.class) {
            if (cachedPrefs != null) return cachedPrefs;
            Context appCtx = context.getApplicationContext();
            try {
                SharedPreferences securePrefs = createEncryptedPrefs(appCtx);
                migrateLegacyPrefsIfNeeded(appCtx, securePrefs);
                cachedPrefs = securePrefs;
            } catch (Throwable firstError) {
                // Xóa file encrypted prefs bị hỏng (lỗi Keystore/AEADBadTagException) rồi tạo lại
                try {
                    appCtx.deleteSharedPreferences(SECURE_PREF_NAME);
                    SharedPreferences recreated = createEncryptedPrefs(appCtx);
                    migrateLegacyPrefsIfNeeded(appCtx, recreated);
                    cachedPrefs = recreated;
                } catch (Throwable fallbackError) {
                    if (BuildConfig.DEBUG) {
                        Log.w("TokenManager", "EncryptedSharedPreferences unavailable in DEBUG build; using fallback prefs", fallbackError);
                        cachedPrefs = appCtx.getSharedPreferences(LEGACY_PREF_NAME, Context.MODE_PRIVATE);
                    } else {
                        Log.e("TokenManager", "EncryptedSharedPreferences failed in release; clearing corrupted keystore state", fallbackError);
                        try {
                            appCtx.deleteSharedPreferences(SECURE_PREF_NAME);
                            appCtx.deleteSharedPreferences(LEGACY_PREF_NAME);
                        } catch (Throwable ignored) {}
                        cachedPrefs = new InMemorySharedPreferences();
                    }
                }
            }
            return cachedPrefs;
        }
    }

    /** Fallback bộ nhớ tạm (không ghi plaintext ra đĩa) khi Keystore lỗi ở bản release. */
    private static final class InMemorySharedPreferences implements SharedPreferences {
        private final java.util.concurrent.ConcurrentHashMap<String, Object> store = new java.util.concurrent.ConcurrentHashMap<>();

        @Override public Map<String, ?> getAll() { return new java.util.HashMap<>(store); }
        @Nullable @Override public String getString(String key, @Nullable String defValue) {
            Object v = store.get(key);
            return v instanceof String ? (String) v : defValue;
        }
        @Nullable @Override public java.util.Set<String> getStringSet(String key, @Nullable java.util.Set<String> defValues) { return defValues; }
        @Override public int getInt(String key, int defValue) {
            Object v = store.get(key);
            return v instanceof Integer ? (Integer) v : defValue;
        }
        @Override public long getLong(String key, long defValue) {
            Object v = store.get(key);
            return v instanceof Long ? (Long) v : defValue;
        }
        @Override public float getFloat(String key, float defValue) {
            Object v = store.get(key);
            return v instanceof Float ? (Float) v : defValue;
        }
        @Override public boolean getBoolean(String key, boolean defValue) {
            Object v = store.get(key);
            return v instanceof Boolean ? (Boolean) v : defValue;
        }
        @Override public boolean contains(String key) { return store.containsKey(key); }
        @Override public Editor edit() {
            return new Editor() {
                @Override public Editor putString(String key, @Nullable String value) { if (value == null) store.remove(key); else store.put(key, value); return this; }
                @Override public Editor putStringSet(String key, @Nullable java.util.Set<String> values) { return this; }
                @Override public Editor putInt(String key, int value) { store.put(key, value); return this; }
                @Override public Editor putLong(String key, long value) { store.put(key, value); return this; }
                @Override public Editor putFloat(String key, float value) { store.put(key, value); return this; }
                @Override public Editor putBoolean(String key, boolean value) { store.put(key, value); return this; }
                @Override public Editor remove(String key) { store.remove(key); return this; }
                @Override public Editor clear() { store.clear(); return this; }
                @Override public boolean commit() { return true; }
                @Override public void apply() {}
            };
        }
        @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {}
        @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {}
    }

    private static SharedPreferences createEncryptedPrefs(Context appCtx) throws Exception {
        MasterKey masterKey = new MasterKey.Builder(appCtx)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build();
        return EncryptedSharedPreferences.create(
                appCtx,
                SECURE_PREF_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        );
    }

    private static void migrateLegacyPrefsIfNeeded(Context appCtx, SharedPreferences securePrefs) {
        SharedPreferences legacy = appCtx.getSharedPreferences(LEGACY_PREF_NAME, Context.MODE_PRIVATE);
        Map<String, ?> all = legacy.getAll();
        if (all == null || all.isEmpty()) return;

        SharedPreferences.Editor editor = securePrefs.edit();
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            Object val = entry.getValue();
            if (val instanceof String) editor.putString(entry.getKey(), (String) val);
            else if (val instanceof Long) editor.putLong(entry.getKey(), (Long) val);
            else if (val instanceof Boolean) editor.putBoolean(entry.getKey(), (Boolean) val);
            else if (val instanceof Integer) editor.putInt(entry.getKey(), (Integer) val);
        }
        editor.apply();
        legacy.edit().clear().apply();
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

    public static void setRequiresEkyc(Context context, boolean requiresEkyc) {
        getPrefs(context).edit().putBoolean(KEY_REQUIRES_EKYC, requiresEkyc).apply();
    }

    public static boolean isRequiresEkyc(Context context) {
        return getPrefs(context).getBoolean(KEY_REQUIRES_EKYC, false);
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

    /** Cập nhật access_token và refresh_token mới sau khi rotate thành công. */
    public static void updateTokens(Context context, String accessToken, @Nullable String refreshToken) {
        SharedPreferences.Editor editor = getPrefs(context).edit()
                .putString(KEY_ACCESS_TOKEN, accessToken);
        if (refreshToken != null && !refreshToken.isEmpty()) {
            editor.putString(KEY_REFRESH_TOKEN, refreshToken);
        }
        editor.apply();
        ChatSocketManager.getInstance().reconnectIfInitialized(context);
    }

    /** Cập nhật access token sau khi refresh thành công. */
    public static void updateAccessToken(Context context, String accessToken) {
        updateTokens(context, accessToken, null);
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
            java.util.Map<String, String> body = new java.util.HashMap<>();
            body.put("refresh_token", refreshToken != null ? refreshToken : "");
            RetrofitClient.getApiService()
                    .logout(token, body)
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
        if (isLoggedIn(activity) && !isRequiresEkyc(activity)
                && expectedRole.equalsIgnoreCase(getUserRole(activity))) {
            return true;
        }
        redirectToLogin(activity);
        activity.finish();
        return false;
    }

    private static final String APP_PREFS = "AvaroomAppPrefs";
    private static final String KEY_HAS_SEEN_ONBOARDING = "has_seen_onboarding";

    public static boolean hasSeenOnboarding(Context context) {
        if (context == null) return false;
        return context.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_HAS_SEEN_ONBOARDING, false);
    }

    public static void markOnboardingSeen(Context context) {
        if (context == null) return;
        context.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_HAS_SEEN_ONBOARDING, true)
                .apply();
    }

    /** Hiển thị hộp thoại xác nhận trước khi đăng xuất. */
    public static void confirmAndLogout(@NonNull Fragment fragment) {
        if (!fragment.isAdded()) return;
        new AlertDialog.Builder(fragment.requireContext())
                .setTitle("Đăng xuất")
                .setMessage("Bạn có chắc muốn đăng xuất khỏi tài khoản hiện tại?")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Đăng xuất", (dialog, which) -> {
                    if (fragment.getActivity() != null) {
                        markOnboardingSeen(fragment.requireContext());
                        logout(fragment.requireActivity());
                    }
                })
                .show();
    }

    /** Đưa người dùng về MainActivity với task mới (dùng khi 401 hoặc sai role). */
    public static void redirectToLogin(Context context) {
        if (context == null) return;
        Intent intent = new Intent(context, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        context.startActivity(intent);
    }

    /** Mở liên kết pháp lý (Chính sách bảo mật / Điều khoản) bằng trình duyệt mặc định. */
    public static void openExternalUrl(@NonNull Fragment fragment, @Nullable String url) {
        if (!fragment.isAdded() || url == null || url.trim().isEmpty()) return;
        try {
            fragment.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url.trim())));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(fragment.requireContext(), "Không tìm thấy trình duyệt để mở liên kết", Toast.LENGTH_SHORT).show();
        }
    }

    /** Hiển thị hộp thoại xác nhận và xóa tài khoản hiện tại theo chuẩn Google Play. */
    public static void confirmAndDeleteAccount(@NonNull Fragment fragment) {
        if (!fragment.isAdded()) return;
        new AlertDialog.Builder(fragment.requireContext())
                .setTitle("Xóa tài khoản vĩnh viễn")
                .setMessage("Toàn bộ phiên đăng nhập, thông tin cá nhân và tin đăng/bài viết đang hoạt động của bạn sẽ bị xóa hoặc ẩn vĩnh viễn. Hành động này không thể hoàn tác.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xác nhận xóa", (dialog, which) -> executeDeleteAccount(fragment))
                .show();
    }

    private static void executeDeleteAccount(@NonNull Fragment fragment) {
        if (!fragment.isAdded()) return;
        Context appCtx = fragment.requireContext().getApplicationContext();
        String token = getToken(appCtx);
        if (token == null || token.isEmpty()) {
            redirectToLogin(appCtx);
            return;
        }
        RetrofitClient.getApiService().deleteAccount(token).enqueue(new Callback<ApiResponse<Object>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Object>> call, @NonNull Response<ApiResponse<Object>> response) {
                if (response.isSuccessful()) {
                    ChatSocketManager.getInstance().disconnect();
                    clearSession(appCtx);
                    Toast.makeText(appCtx, "Tài khoản đã được xóa", Toast.LENGTH_SHORT).show();
                    redirectToLogin(appCtx);
                } else if (fragment.isAdded()) {
                    Toast.makeText(fragment.requireContext(), "Không thể xóa tài khoản (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Object>> call, @NonNull Throwable t) {
                if (fragment.isAdded()) {
                    Toast.makeText(fragment.requireContext(), "Lỗi kết nối khi xóa tài khoản", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }
}
