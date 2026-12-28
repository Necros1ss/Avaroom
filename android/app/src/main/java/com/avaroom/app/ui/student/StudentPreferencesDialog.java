package com.avaroom.app.ui.student;

import android.content.Context;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.utils.RoomActionHelper;
import com.avaroom.app.utils.TokenManager;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.slider.RangeSlider;

import java.text.NumberFormat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * BottomSheet bộ lọc Đề xuất & lưu nhu cầu tìm trọ (GET/PUT /api/student/preferences).
 */
public final class StudentPreferencesDialog {

    public interface OnRecommendFilterListener {
        void onApply(float minArea, @Nullable String roomCategory, float minLandlordRating);
        void onResetToLatest();
    }

    public static final String[] HABIT_PRESETS = {
            "Ngủ sớm",
            "Ngủ muộn",
            "Không hút thuốc",
            "Yên tĩnh",
            "Sạch sẽ",
            "Nuôi thú cưng",
            "Được nấu ăn",
            "Giờ giấc tự do"
    };

    private static final String[] DISTRICT_PRESETS = {
            "Thủ Đức", "Quận 1", "Quận 3", "Quận 10", "Bình Thạnh", "Gò Vấp", "Quận 7"
    };

    private static final String[] AMENITY_PRESETS = {
            "WiFi", "Điều hòa", "Giữ xe", "WC riêng", "Bếp", "An ninh", "Máy giặt"
    };

    private StudentPreferencesDialog() {}

    public static void show(@NonNull Fragment fragment, @Nullable Runnable onSaved) {
        show(fragment, 0f, 0f, new OnRecommendFilterListener() {
            @Override
            public void onApply(float minArea, @Nullable String roomCategory, float minLandlordRating) {
                if (onSaved != null) onSaved.run();
            }

            @Override
            public void onResetToLatest() {}
        });
    }

    public static void show(@NonNull Fragment fragment,
                            float initialMinArea,
                            float initialMinLandlordRating,
                            @Nullable OnRecommendFilterListener listener) {
        Context ctx = fragment.getContext();
        if (ctx == null || !fragment.isAdded()) return;
        String token = TokenManager.getToken(ctx);
        if (token == null || token.isEmpty()) {
            Toast.makeText(ctx, "Vui lòng đăng nhập để dùng bộ lọc Đề xuất", Toast.LENGTH_SHORT).show();
            return;
        }

        float d = ctx.getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * d);

        BottomSheetDialog dialog = new BottomSheetDialog(ctx);
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ContextCompat.getColor(ctx, R.color.bg_white));
        root.setPadding(pad, pad, pad, pad);

        // Header
        TextView tvHeader = new TextView(ctx);
        tvHeader.setText("✨ Bộ lọc Đề xuất");
        tvHeader.setTextColor(ContextCompat.getColor(ctx, R.color.primary_black));
        tvHeader.setTextSize(17f);
        tvHeader.setTypeface(null, Typeface.BOLD);
        root.addView(tvHeader);

        TextView tvSub = new TextView(ctx);
        tvSub.setText("Điều chỉnh tiêu chí để hệ thống xếp hạng Top 25 phòng phù hợp nhất");
        tvSub.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary));
        tvSub.setTextSize(12f);
        tvSub.setPadding(0, Math.round(2 * d), 0, Math.round(10 * d));
        root.addView(tvSub);

        ScrollView scrollView = new ScrollView(ctx);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(420 * d));
        scrollView.setLayoutParams(scrollLp);

        LinearLayout layout = new LinearLayout(ctx);
        layout.setOrientation(LinearLayout.VERTICAL);
        scrollView.addView(layout);
        root.addView(scrollView);

        // 1. Loại phòng trọ: Tất cả / Phòng chủ trọ / Ở ghép
        addSectionTitle(ctx, layout, "Loại phòng trọ", d);
        String[] catLabels = {"Tất cả", "Phòng chủ trọ", "Ở ghép"};
        ChipGroup cgCategory = addSingleChoiceChips(ctx, layout, catLabels, 0);

        String[] landlordTypeKeys = {"", "PRIVATE_ROOM", "MINI_APARTMENT", "DORMITORY", "WHOLE_HOUSE"};
        String[] landlordTypeLabels = {"Mọi loại chủ trọ", "Phòng trọ riêng", "Chung cư mini", "Ký túc xá", "Nhà nguyên căn"};
        ChipGroup cgLandlordTypes = addSingleChoiceChips(ctx, layout, landlordTypeLabels, 0);
        cgLandlordTypes.setVisibility(View.GONE);

        cgCategory.setOnCheckedStateChangeListener((group, checkedIds) -> {
            int idx = getSelectedChipIndex(group);
            cgLandlordTypes.setVisibility(idx == 1 ? View.VISIBLE : View.GONE);
        });

        // 2. Giới tính
        addSectionTitle(ctx, layout, "Giới tính", d);
        String[] genderKeys = {"ANY", "MALE", "FEMALE"};
        String[] genderLabels = {"Không yêu cầu", "Nam", "Nữ"};
        ChipGroup cgGender = addSingleChoiceChips(ctx, layout, genderLabels, 0);

        // 3. Giá tiền
        addSectionTitle(ctx, layout, "Giá tiền (VNĐ/tháng)", d);
        final float priceMaxLimit = 10_000_000f;
        final float priceStep = 500_000f;
        RangeSlider priceSlider = new RangeSlider(ctx);
        priceSlider.setValueFrom(0f);
        priceSlider.setValueTo(priceMaxLimit);
        priceSlider.setStepSize(priceStep);
        priceSlider.setValues(0f, priceMaxLimit);
        layout.addView(priceSlider);

        TextView tvPriceRange = new TextView(ctx);
        tvPriceRange.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary));
        tvPriceRange.setTextSize(13f);
        tvPriceRange.setPadding(0, 0, 0, Math.round(4 * d));
        layout.addView(tvPriceRange);

        LinearLayout priceInputRow = new LinearLayout(ctx);
        priceInputRow.setOrientation(LinearLayout.HORIZONTAL);
        priceInputRow.setPadding(0, Math.round(2 * d), 0, Math.round(4 * d));

        EditText etMinPrice = new EditText(ctx);
        etMinPrice.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        etMinPrice.setHint("Tối thiểu (đ)");
        etMinPrice.setInputType(InputType.TYPE_CLASS_NUMBER);
        etMinPrice.setTextSize(13f);
        etMinPrice.setText("0");

        EditText etMaxPrice = new EditText(ctx);
        LinearLayout.LayoutParams maxPriceLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        maxPriceLp.setMarginStart(Math.round(8 * d));
        etMaxPrice.setLayoutParams(maxPriceLp);
        etMaxPrice.setHint("Tối đa (đ)");
        etMaxPrice.setInputType(InputType.TYPE_CLASS_NUMBER);
        etMaxPrice.setTextSize(13f);
        etMaxPrice.setText(String.valueOf((long) priceMaxLimit));

        priceInputRow.addView(etMinPrice);
        priceInputRow.addView(etMaxPrice);
        layout.addView(priceInputRow);

        NumberFormat vndFormat = NumberFormat.getInstance(new Locale("vi", "VN"));
        final boolean[] isSyncingPrice = {false};

        Runnable updatePriceLabel = () -> {
            List<Float> vals = priceSlider.getValues();
            long minV = parseLongOr(etMinPrice.getText().toString(), vals.get(0).longValue());
            long maxV = parseLongOr(etMaxPrice.getText().toString(), vals.get(1).longValue());
            tvPriceRange.setText(vndFormat.format(minV) + " đ – " + vndFormat.format(maxV) + " đ");
        };

        Runnable syncInputsFromSlider = () -> {
            isSyncingPrice[0] = true;
            List<Float> vals = priceSlider.getValues();
            long minV = vals.get(0).longValue();
            long maxV = vals.get(1).longValue();
            etMinPrice.setText(String.valueOf(minV));
            etMaxPrice.setText(String.valueOf(maxV));
            tvPriceRange.setText(vndFormat.format(minV) + " đ – " + vndFormat.format(maxV) + " đ");
            isSyncingPrice[0] = false;
        };

        Runnable syncSliderFromInputs = () -> {
            if (isSyncingPrice[0]) return;
            isSyncingPrice[0] = true;
            long rawMin = Math.max(0L, parseLongOr(etMinPrice.getText().toString(), 0L));
            long rawMax = Math.max(0L, parseLongOr(etMaxPrice.getText().toString(), (long) priceMaxLimit));
            float snapMin = Math.max(0f, Math.min(priceMaxLimit, Math.round(rawMin / priceStep) * priceStep));
            float snapMax = Math.max(0f, Math.min(priceMaxLimit, Math.round(rawMax / priceStep) * priceStep));
            if (snapMin > snapMax) {
                snapMax = snapMin;
            }
            priceSlider.setValues(snapMin, snapMax);
            tvPriceRange.setText(vndFormat.format(rawMin) + " đ – " + vndFormat.format(rawMax) + " đ");
            isSyncingPrice[0] = false;
        };

        TextWatcher priceTextWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { syncSliderFromInputs.run(); }
        };
        etMinPrice.addTextChangedListener(priceTextWatcher);
        etMaxPrice.addTextChangedListener(priceTextWatcher);

        updatePriceLabel.run();
        priceSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (fromUser) syncInputsFromSlider.run();
        });

        // 4. Diện tích
        addSectionTitle(ctx, layout, "Diện tích (m²)", d);
        final float areaMaxLimit = 100f;
        final float areaStep = 5f;
        float initMinArea = Math.max(0f, Math.min(areaMaxLimit, Math.round(initialMinArea / areaStep) * areaStep));
        RangeSlider areaSlider = new RangeSlider(ctx);
        areaSlider.setValueFrom(0f);
        areaSlider.setValueTo(areaMaxLimit);
        areaSlider.setStepSize(areaStep);
        areaSlider.setValues(initMinArea, areaMaxLimit);
        layout.addView(areaSlider);

        TextView tvAreaRange = new TextView(ctx);
        tvAreaRange.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary));
        tvAreaRange.setTextSize(13f);
        tvAreaRange.setPadding(0, 0, 0, Math.round(4 * d));
        layout.addView(tvAreaRange);

        Runnable updateAreaLabel = () -> {
            List<Float> vals = areaSlider.getValues();
            int minA = vals.get(0).intValue();
            int maxA = vals.get(1).intValue();
            tvAreaRange.setText(minA + " m² – " + maxA + " m²");
        };
        updateAreaLabel.run();
        areaSlider.addOnChangeListener((slider, value, fromUser) -> updateAreaLabel.run());

        // 4b. Đánh giá chủ trọ (sao)
        addSectionTitle(ctx, layout, "Đánh giá chủ trọ (sao)", d);
        float[] ratingValues = {0f, 3.0f, 3.5f, 4.0f, 4.5f};
        String[] ratingLabels = {"Tất cả", "★ ≥ 3.0", "★ ≥ 3.5", "★ ≥ 4.0", "★ ≥ 4.5"};
        int initRatingIdx = 0;
        for (int i = 0; i < ratingValues.length; i++) {
            if (Math.abs(ratingValues[i] - initialMinLandlordRating) < 0.05f) {
                initRatingIdx = i;
                break;
            }
        }
        ChipGroup cgLandlordRating = addSingleChoiceChips(ctx, layout, ratingLabels, initRatingIdx);

        // 5. Tiện ích
        addSectionTitle(ctx, layout, "Tiện ích", d);
        ChipGroup cgAmenities = addMultiChoiceChips(ctx, layout, AMENITY_PRESETS);

        // 6. Khu vực & Trường ĐH ưu tiên
        addSectionTitle(ctx, layout, "Trường đại học & Bán kính (km)", d);
        Spinner spUni = new Spinner(ctx);
        List<String> uniNames = new ArrayList<>();
        List<Long> uniIds = new ArrayList<>();
        uniNames.add("Không giới hạn");
        uniIds.add(-1L);
        ArrayAdapter<String> uniAdapter = new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_dropdown_item, uniNames);
        spUni.setAdapter(uniAdapter);
        layout.addView(spUni);

        EditText etDist = new EditText(ctx);
        etDist.setHint("Bán kính tối đa (VD: 5 km)");
        etDist.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etDist.setText("5");
        etDist.setTextSize(13f);
        layout.addView(etDist);

        addSectionTitle(ctx, layout, "Khu vực / Quận ưu tiên", d);
        ChipGroup cgDistricts = addMultiChoiceChips(ctx, layout, DISTRICT_PRESETS);

        final long[] savedUniId = {-1L};
        Runnable applySavedUniSelection = () -> {
            if (savedUniId[0] <= 0) return;
            for (int i = 0; i < uniIds.size(); i++) {
                if (uniIds.get(i) == savedUniId[0]) {
                    spUni.setSelection(i);
                    break;
                }
            }
        };

        // Load universities & current preferences
        RetrofitClient.getApiService().getUniversities(null)
                .enqueue(new Callback<ApiResponse<List<Map<String, Object>>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<List<Map<String, Object>>>> call,
                                           @NonNull Response<ApiResponse<List<Map<String, Object>>>> response) {
                        if (!fragment.isAdded() || !dialog.isShowing()) return;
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
                            applySavedUniSelection.run();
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
                        if (!fragment.isAdded() || !dialog.isShowing()) return;
                        if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                            Map<String, Object> pref = response.body().getData();
                            long savedMinRaw = 0L;
                            long savedMaxRaw = (long) priceMaxLimit;
                            if (pref.get("budget_min") instanceof Number) {
                                savedMinRaw = Math.max(0L, ((Number) pref.get("budget_min")).longValue());
                            }
                            if (pref.get("budget_max") instanceof Number) {
                                savedMaxRaw = Math.max(0L, ((Number) pref.get("budget_max")).longValue());
                            }
                            if (savedMinRaw > savedMaxRaw) {
                                savedMaxRaw = savedMinRaw;
                            }
                            float savedMinPrice = Math.max(0f, Math.min(priceMaxLimit, Math.round(savedMinRaw / priceStep) * priceStep));
                            float savedMaxPrice = Math.max(0f, Math.min(priceMaxLimit, Math.round(savedMaxRaw / priceStep) * priceStep));
                            if (savedMinPrice > savedMaxPrice) {
                                savedMaxPrice = savedMinPrice;
                            }
                            isSyncingPrice[0] = true;
                            priceSlider.setValues(savedMinPrice, savedMaxPrice);
                            etMinPrice.setText(String.valueOf(savedMinRaw));
                            etMaxPrice.setText(String.valueOf(savedMaxRaw));
                            tvPriceRange.setText(vndFormat.format(savedMinRaw) + " đ – " + vndFormat.format(savedMaxRaw) + " đ");
                            isSyncingPrice[0] = false;

                            if (pref.get("max_distance_km") instanceof Number) {
                                etDist.setText(String.valueOf(((Number) pref.get("max_distance_km")).doubleValue()));
                            }
                            if (pref.get("min_area") instanceof Number) {
                                float savedArea = ((Number) pref.get("min_area")).floatValue();
                                float snappedArea = Math.max(0f, Math.min(areaMaxLimit, Math.round(savedArea / areaStep) * areaStep));
                                float currentMaxArea = Math.max(snappedArea, areaSlider.getValues().get(1));
                                areaSlider.setValues(snappedArea, currentMaxArea);
                                updateAreaLabel.run();
                            }
                            long uniId = RoomActionHelper.parseLongId(pref.get("university_id"));
                            if (uniId > 0) {
                                savedUniId[0] = uniId;
                                applySavedUniSelection.run();
                            }
                            Object rawTypes = pref.get("preferred_room_types");
                            if (rawTypes instanceof List && !((List<?>) rawTypes).isEmpty()) {
                                String firstType = String.valueOf(((List<?>) rawTypes).get(0));
                                if ("SHARED_ROOM".equals(firstType)) {
                                    selectChipAt(cgCategory, 2);
                                } else {
                                    selectChipAt(cgCategory, 1);
                                    for (int i = 0; i < landlordTypeKeys.length; i++) {
                                        if (landlordTypeKeys[i].equals(firstType)) {
                                            selectChipAt(cgLandlordTypes, i);
                                            break;
                                        }
                                    }
                                }
                            } else if (Boolean.TRUE.equals(pref.get("need_roommate"))) {
                                selectChipAt(cgCategory, 2);
                            }

                            Object rawGender = pref.get("preferred_roommate_gender");
                            if (rawGender != null) {
                                String g = String.valueOf(rawGender).toUpperCase(Locale.ROOT);
                                for (int i = 0; i < genderKeys.length; i++) {
                                    if (genderKeys[i].equals(g)) {
                                        selectChipAt(cgGender, i);
                                        break;
                                    }
                                }
                            }
                            applyCheckedChips(cgDistricts, pref.get("preferred_districts"));
                            applyCheckedChips(cgAmenities, pref.get("desired_amenities"));
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {}
                });

        // Bottom buttons
        LinearLayout actions = new LinearLayout(ctx);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, Math.round(12 * d), 0, 0);

        TextView btnReset = new TextView(ctx);
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(0, Math.round(44 * d), 1f);
        resetLp.setMarginEnd(Math.round(8 * d));
        btnReset.setLayoutParams(resetLp);
        btnReset.setBackgroundResource(R.drawable.bg_input_field);
        btnReset.setGravity(Gravity.CENTER);
        btnReset.setText("Mới nhất");
        btnReset.setTextColor(ContextCompat.getColor(ctx, R.color.primary_black));
        btnReset.setTextSize(13.5f);
        btnReset.setTypeface(null, Typeface.BOLD);
        btnReset.setOnClickListener(v -> {
            dialog.dismiss();
            if (listener != null) listener.onResetToLatest();
        });

        TextView btnApply = new TextView(ctx);
        LinearLayout.LayoutParams applyLp = new LinearLayout.LayoutParams(0, Math.round(44 * d), 1.4f);
        btnApply.setLayoutParams(applyLp);
        btnApply.setBackgroundResource(R.drawable.bg_button_primary);
        btnApply.setGravity(Gravity.CENTER);
        btnApply.setText("Áp dụng đề xuất");
        btnApply.setTextColor(ContextCompat.getColor(ctx, R.color.bg_white));
        btnApply.setTextSize(13.5f);
        btnApply.setTypeface(null, Typeface.BOLD);
        btnApply.setOnClickListener(v -> {
            Map<String, Object> body = new HashMap<>();
            int uniPos = spUni.getSelectedItemPosition();
            if (uniPos >= 0 && uniPos < uniIds.size() && uniIds.get(uniPos) > 0) {
                body.put("university_id", uniIds.get(uniPos));
            } else if (savedUniId[0] > 0 && uniIds.size() == 1) {
                body.put("university_id", savedUniId[0]);
            } else {
                body.put("university_id", null);
            }

            List<Float> priceVals = priceSlider.getValues();
            long minPrice = parseLongOr(etMinPrice.getText().toString(), priceVals.get(0).longValue());
            long maxPrice = parseLongOr(etMaxPrice.getText().toString(), priceVals.get(1).longValue());
            if (minPrice > maxPrice && maxPrice > 0) {
                long tmp = minPrice;
                minPrice = maxPrice;
                maxPrice = tmp;
            }
            String distStr = etDist.getText().toString().trim();
            if (minPrice > 0) {
                body.put("budget_min", minPrice);
            }
            if (maxPrice > 0 && maxPrice < (long) priceMaxLimit) {
                body.put("budget_max", maxPrice);
            }
            if (!distStr.isEmpty()) {
                try {
                    double dist = Math.max(0.5, Math.min(50.0, Double.parseDouble(distStr)));
                    body.put("max_distance_km", dist);
                } catch (NumberFormatException ignored) {}
            }

            int catIdx = getSelectedChipIndex(cgCategory);
            String roomCategory = null;
            if (catIdx == 2) {
                roomCategory = "SHARED_ROOM";
                body.put("preferred_room_types", Collections.singletonList("SHARED_ROOM"));
                body.put("need_roommate", true);
            } else if (catIdx == 1) {
                roomCategory = "LANDLORD";
                int typeIdx = Math.max(0, getSelectedChipIndex(cgLandlordTypes));
                String subType = landlordTypeKeys[typeIdx];
                body.put("preferred_room_types", subType.isEmpty()
                        ? Collections.emptyList()
                        : Collections.singletonList(subType));
                body.put("need_roommate", false);
            } else {
                body.put("preferred_room_types", Collections.emptyList());
                body.put("need_roommate", false);
            }

            int genderIdx = Math.max(0, getSelectedChipIndex(cgGender));
            body.put("preferred_roommate_gender", genderKeys[genderIdx]);

            float minArea = areaSlider.getValues().get(0);
            if (minArea > 0f) {
                body.put("min_area", minArea);
            }

            body.put("preferred_districts", collectCheckedChips(cgDistricts));
            body.put("desired_amenities", collectCheckedChips(cgAmenities));

            int ratingIdx = Math.max(0, getSelectedChipIndex(cgLandlordRating));
            final float minLandlordRating = ratingValues[ratingIdx];
            final String finalCategory = roomCategory;
            btnApply.setEnabled(false);
            RetrofitClient.getApiService().updateStudentPreferences(token, body)
                    .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                        @Override
                        public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                               @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                            if (!fragment.isAdded()) return;
                            btnApply.setEnabled(true);
                            if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                                dialog.dismiss();
                                if (listener != null) listener.onApply(minArea, finalCategory, minLandlordRating);
                            } else {
                                Toast.makeText(fragment.requireContext(), "Lưu bộ lọc thất bại (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                            }
                        }

                        @Override
                        public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                            if (!fragment.isAdded()) return;
                            btnApply.setEnabled(true);
                            Toast.makeText(fragment.requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
        });

        actions.addView(btnReset);
        actions.addView(btnApply);
        root.addView(actions);

        dialog.setContentView(root);
        dialog.show();
    }

    private static long parseLongOr(@Nullable String s, long fallback) {
        if (s == null) return fallback;
        String cleaned = s.replaceAll("[^0-9]", "");
        if (cleaned.isEmpty()) return fallback;
        try {
            return Long.parseLong(cleaned);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static void addSectionTitle(Context ctx, LinearLayout parent, String title, float d) {
        TextView tv = new TextView(ctx);
        tv.setText(title);
        tv.setTextColor(ContextCompat.getColor(ctx, R.color.primary_black));
        tv.setTextSize(13f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(0, Math.round(12 * d), 0, Math.round(4 * d));
        parent.addView(tv);
    }

    private static ChipGroup addSingleChoiceChips(Context ctx, LinearLayout parent, String[] labels, int defaultIndex) {
        ChipGroup cg = new ChipGroup(ctx);
        cg.setSingleSelection(true);
        cg.setSelectionRequired(defaultIndex >= 0);
        for (int i = 0; i < labels.length; i++) {
            Chip chip = new Chip(ctx);
            chip.setId(View.generateViewId());
            chip.setText(labels[i]);
            chip.setCheckable(true);
            chip.setChecked(i == defaultIndex);
            cg.addView(chip);
        }
        parent.addView(cg);
        return cg;
    }

    private static ChipGroup addMultiChoiceChips(Context ctx, LinearLayout parent, String[] labels) {
        ChipGroup cg = new ChipGroup(ctx);
        for (String label : labels) {
            Chip chip = new Chip(ctx);
            chip.setId(View.generateViewId());
            chip.setText(label);
            chip.setCheckable(true);
            cg.addView(chip);
        }
        parent.addView(cg);
        return cg;
    }

    private static int getSelectedChipIndex(ChipGroup group) {
        int checkedId = group.getCheckedChipId();
        for (int i = 0; i < group.getChildCount(); i++) {
            if (group.getChildAt(i).getId() == checkedId) return i;
        }
        return -1;
    }

    private static void selectChipAt(ChipGroup group, int index) {
        if (index >= 0 && index < group.getChildCount()) {
            View child = group.getChildAt(index);
            if (child instanceof Chip) ((Chip) child).setChecked(true);
        }
    }

    private static void applyCheckedChips(ChipGroup group, @Nullable Object rawList) {
        if (!(rawList instanceof List)) return;
        for (Object item : (List<?>) rawList) {
            if (item == null) continue;
            String lower = String.valueOf(item).trim().toLowerCase(Locale.ROOT);
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child instanceof Chip) {
                    Chip chip = (Chip) child;
                    if (chip.getText().toString().trim().toLowerCase(Locale.ROOT).equals(lower)) {
                        chip.setChecked(true);
                    }
                }
            }
        }
    }

    private static List<String> collectCheckedChips(ChipGroup group) {
        List<String> list = new ArrayList<>();
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof Chip && ((Chip) child).isChecked()) {
                list.add(((Chip) child).getText().toString().trim());
            }
        }
        return list;
    }
}
