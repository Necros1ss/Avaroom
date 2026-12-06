package com.avaroom.app.ui.student;

import android.app.AlertDialog;
import android.content.Context;
import android.text.InputType;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.utils.RoomActionHelper;
import com.avaroom.app.utils.TokenManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Dialog cài đặt nhu cầu tìm trọ cho AI Gợi ý (GET/PUT /api/student/preferences).
 */
public final class StudentPreferencesDialog {

    private StudentPreferencesDialog() {}

    public static void show(@NonNull Fragment fragment, @Nullable Runnable onSaved) {
        Context ctx = fragment.getContext();
        if (ctx == null || !fragment.isAdded()) return;
        String token = TokenManager.getToken(ctx);
        if (token == null || token.isEmpty()) {
            Toast.makeText(ctx, "Vui lòng đăng nhập để cài đặt nhu cầu tìm trọ", Toast.LENGTH_SHORT).show();
            return;
        }

        LinearLayout layout = new LinearLayout(ctx);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 28, 48, 16);

        TextView tvUni = new TextView(ctx);
        tvUni.setText("Trường đại học ưu tiên");
        layout.addView(tvUni);

        Spinner spUni = new Spinner(ctx);
        List<String> uniNames = new ArrayList<>();
        List<Long> uniIds = new ArrayList<>();
        uniNames.add("Không giới hạn");
        uniIds.add(-1L);
        ArrayAdapter<String> uniAdapter = new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, uniNames);
        spUni.setAdapter(uniAdapter);
        layout.addView(spUni);

        TextView tvBudget = new TextView(ctx);
        tvBudget.setText("Ngân sách (VNĐ/tháng)");
        tvBudget.setPadding(0, 20, 0, 4);
        layout.addView(tvBudget);

        EditText etMin = new EditText(ctx);
        etMin.setHint("Tối thiểu (VD: 1500000)");
        etMin.setInputType(InputType.TYPE_CLASS_NUMBER);
        layout.addView(etMin);

        EditText etMax = new EditText(ctx);
        etMax.setHint("Tối đa (VD: 4500000)");
        etMax.setInputType(InputType.TYPE_CLASS_NUMBER);
        layout.addView(etMax);

        TextView tvDist = new TextView(ctx);
        tvDist.setText("Bán kính tối đa (km)");
        tvDist.setPadding(0, 20, 0, 4);
        layout.addView(tvDist);

        EditText etDist = new EditText(ctx);
        etDist.setHint("VD: 3");
        etDist.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etDist.setText("3");
        layout.addView(etDist);

        TextView tvType = new TextView(ctx);
        tvType.setText("Loại phòng ưu tiên");
        tvType.setPadding(0, 20, 0, 4);
        layout.addView(tvType);

        String[] typeKeys = {"", "PRIVATE_ROOM", "MINI_APARTMENT", "DORMITORY", "SHARED_ROOM", "WHOLE_HOUSE"};
        String[] typeLabels = {"Tất cả loại phòng", "Phòng trọ riêng", "Chung cư mini", "Ký túc xá", "Ở ghép", "Nhà nguyên căn"};
        Spinner spType = new Spinner(ctx);
        spType.setAdapter(new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, typeLabels));
        layout.addView(spType);

        // Load universities & current preferences
        RetrofitClient.getApiService().getUniversities(null)
                .enqueue(new Callback<ApiResponse<List<Map<String, Object>>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<List<Map<String, Object>>>> call,
                                           @NonNull Response<ApiResponse<List<Map<String, Object>>>> response) {
                        if (!fragment.isAdded()) return;
                        if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                            for (Map<String, Object> u : response.body().getData()) {
                                long id = RoomActionHelper.parseLongId(u.get("id"));
                                String name = u.get("name") != null ? String.valueOf(u.get("name")) : "";
                                if (id > 0 && !name.isEmpty()) {
                                    uniIds.add(id);
                                    uniNames.add(name);
                                }
                            }
                            uniAdapter.notifyDataSetChanged();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<List<Map<String, Object>>>> call, @NonNull Throwable t) {}
                });

        RetrofitClient.getApiService().getStudentPreferences(token)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!fragment.isAdded()) return;
                        if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                            Map<String, Object> d = response.body().getData();
                            if (d.get("budget_min") instanceof Number) {
                                etMin.setText(String.valueOf(((Number) d.get("budget_min")).longValue()));
                            }
                            if (d.get("budget_max") instanceof Number) {
                                etMax.setText(String.valueOf(((Number) d.get("budget_max")).longValue()));
                            }
                            if (d.get("max_distance_km") instanceof Number) {
                                etDist.setText(String.valueOf(((Number) d.get("max_distance_km")).doubleValue()));
                            }
                            long savedUni = RoomActionHelper.parseLongId(d.get("university_id"));
                            if (savedUni > 0) {
                                for (int i = 0; i < uniIds.size(); i++) {
                                    if (uniIds.get(i) == savedUni) {
                                        spUni.setSelection(i);
                                        break;
                                    }
                                }
                            }
                            Object rawTypes = d.get("preferred_room_types");
                            if (rawTypes instanceof List && !((List<?>) rawTypes).isEmpty()) {
                                String firstType = String.valueOf(((List<?>) rawTypes).get(0));
                                for (int i = 0; i < typeKeys.length; i++) {
                                    if (typeKeys[i].equals(firstType)) {
                                        spType.setSelection(i);
                                        break;
                                    }
                                }
                            }
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {}
                });

        new AlertDialog.Builder(ctx)
                .setTitle("Cài đặt nhu cầu tìm trọ (AI)")
                .setView(layout)
                .setPositiveButton("Lưu nhu cầu", (dialog, which) -> {
                    Map<String, Object> body = new HashMap<>();
                    int uniPos = spUni.getSelectedItemPosition();
                    if (uniPos >= 0 && uniPos < uniIds.size() && uniIds.get(uniPos) > 0) {
                        body.put("university_id", uniIds.get(uniPos));
                    } else {
                        body.put("university_id", null);
                    }
                    String minStr = etMin.getText().toString().trim();
                    String maxStr = etMax.getText().toString().trim();
                    String distStr = etDist.getText().toString().trim();
                    if (!minStr.isEmpty()) {
                        try { body.put("budget_min", Long.parseLong(minStr)); } catch (NumberFormatException ignored) {}
                    }
                    if (!maxStr.isEmpty()) {
                        try { body.put("budget_max", Long.parseLong(maxStr)); } catch (NumberFormatException ignored) {}
                    }
                    if (!distStr.isEmpty()) {
                        try {
                            double dist = Math.max(0.5, Math.min(50.0, Double.parseDouble(distStr)));
                            body.put("max_distance_km", dist);
                        } catch (NumberFormatException ignored) {}
                    }
                    String selectedType = typeKeys[spType.getSelectedItemPosition()];
                    body.put("preferred_room_types", selectedType.isEmpty()
                            ? Collections.emptyList()
                            : Collections.singletonList(selectedType));

                    RetrofitClient.getApiService().updateStudentPreferences(token, body)
                            .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                                @Override
                                public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                                       @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                                    if (!fragment.isAdded()) return;
                                    if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                                        Toast.makeText(fragment.requireContext(), "Đã lưu nhu cầu tìm trọ!", Toast.LENGTH_SHORT).show();
                                        if (onSaved != null) onSaved.run();
                                    } else {
                                        Toast.makeText(fragment.requireContext(), "Lưu thất bại (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                                    }
                                }

                                @Override
                                public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                                    if (!fragment.isAdded()) return;
                                    Toast.makeText(fragment.requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                                }
                            });
                })
                .setNegativeButton("Đóng", null)
                .show();
    }
}
