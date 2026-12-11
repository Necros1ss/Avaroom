package com.avaroom.app.ui.landlord;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.avaroom.app.R;
import com.avaroom.app.databinding.FragmentCreatePostStep1Binding;
import com.mapbox.geojson.Point;
import com.mapbox.maps.CameraOptions;
import com.mapbox.maps.Style;
import com.mapbox.maps.plugin.Plugin;
import com.mapbox.maps.plugin.annotation.AnnotationConfig;
import com.mapbox.maps.plugin.annotation.AnnotationPlugin;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationManager;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationManagerKt;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationOptions;
import com.mapbox.maps.plugin.gestures.GesturesUtils;

import java.util.Locale;

public class CreatePostStep1Fragment extends Fragment {

    private FragmentCreatePostStep1Binding binding;
    private String selectedRoomType = "MINI_APARTMENT";
    private String selectedGenderRequirement = "ANY";
    private double pinnedLat = 10.7769;
    private double pinnedLng = 106.6934;
    private PointAnnotationManager pinAnnotationManager;
    private Bitmap pinBitmap;
    private final java.util.ArrayList<String> availableSlots = new java.util.ArrayList<>();
    private final java.util.ArrayList<String> selectedLifestyleTags = new java.util.ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentCreatePostStep1Binding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnBackStep1.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        binding.chipTypeMini.setOnClickListener(v -> selectRoomType(binding.chipTypeMini, "MINI_APARTMENT"));
        binding.chipTypePrivate.setOnClickListener(v -> selectRoomType(binding.chipTypePrivate, "PRIVATE_ROOM"));
        binding.chipTypeShared.setOnClickListener(v -> selectRoomType(binding.chipTypeShared, "SHARED_ROOM"));
        binding.chipTypeDorm.setOnClickListener(v -> selectRoomType(binding.chipTypeDorm, "DORMITORY"));
        binding.chipTypeHouse.setOnClickListener(v -> selectRoomType(binding.chipTypeHouse, "WHOLE_HOUSE"));

        binding.btnNextStep2.setOnClickListener(v -> {
            Bundle args = buildStep1Bundle();
            if (args != null) {
                Navigation.findNavController(v).navigate(R.id.action_step1_to_step2, args);
            }
        });

        setupMiniMap();
        setupAddressGeocode();
        setupGenderAndLifestyleInputs();
        binding.btnAddAvailableSlot.setOnClickListener(v -> openAddSlotPicker());
        renderAvailableSlots();
    }

    private void setupGenderAndLifestyleInputs() {
        String[] genderKeys = {"ANY", "MALE", "FEMALE"};
        String[] genderLabels = {"Không yêu cầu giới tính", "Chỉ Nam", "Chỉ Nữ"};
        binding.spGenderRequirement.setAdapter(new android.widget.ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, genderLabels));
        binding.spGenderRequirement.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < genderKeys.length) {
                    selectedGenderRequirement = genderKeys[position];
                }
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });

        binding.layoutLifestyleChips.removeAllViews();
        float d = getResources().getDisplayMetrics().density;
        int padH = Math.round(14 * d);
        int height = Math.round(36 * d);
        int gap = Math.round(8 * d);
        for (String tag : com.avaroom.app.ui.student.StudentPreferencesDialog.HABIT_PRESETS) {
            TextView chip = new TextView(requireContext());
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, height);
            lp.setMarginEnd(gap);
            chip.setLayoutParams(lp);
            chip.setPadding(padH, 0, padH, 0);
            chip.setGravity(android.view.Gravity.CENTER);
            chip.setText(tag);
            chip.setTextSize(12f);
            applyLifestyleChipStyle(chip, selectedLifestyleTags.contains(tag));
            chip.setOnClickListener(v -> {
                boolean active;
                if (selectedLifestyleTags.contains(tag)) {
                    selectedLifestyleTags.remove(tag);
                    active = false;
                } else {
                    selectedLifestyleTags.add(tag);
                    active = true;
                }
                applyLifestyleChipStyle(chip, active);
            });
            binding.layoutLifestyleChips.addView(chip);
        }
    }

    private void applyLifestyleChipStyle(TextView chip, boolean active) {
        chip.setBackgroundResource(active ? R.drawable.bg_button_primary : R.drawable.bg_chip_pill);
        chip.setTextColor(getResources().getColor(active ? R.color.bg_white : R.color.text_primary, null));
    }

    private void openAddSlotPicker() {
        if (availableSlots.size() >= 12) {
            Toast.makeText(requireContext(), "Tối đa 12 khung giờ rảnh", Toast.LENGTH_SHORT).show();
            return;
        }
        new android.app.TimePickerDialog(requireContext(), (tp1, startH, startM) -> {
            if (!isAdded() || binding == null) return;
            int defaultEndH = Math.min(23, startH + 1);
            new android.app.TimePickerDialog(requireContext(), (tp2, endH, endM) -> {
                if (!isAdded() || binding == null) return;
                if (endH * 60 + endM <= startH * 60 + startM) {
                    Toast.makeText(requireContext(), "Giờ kết thúc phải sau giờ bắt đầu", Toast.LENGTH_SHORT).show();
                    return;
                }
                String slot = String.format(Locale.US, "%02d:%02d-%02d:%02d", startH, startM, endH, endM);
                if (!availableSlots.contains(slot)) {
                    availableSlots.add(slot);
                    java.util.Collections.sort(availableSlots);
                    renderAvailableSlots();
                } else {
                    Toast.makeText(requireContext(), "Khung giờ này đã được thêm", Toast.LENGTH_SHORT).show();
                }
            }, defaultEndH, startM, true).show();
        }, 9, 0, true).show();
    }

    private void renderAvailableSlots() {
        if (!isAdded() || binding == null) return;
        binding.layoutLandlordSlots.removeAllViews();
        float d = getResources().getDisplayMetrics().density;
        int padH = Math.round(12 * d);
        int padV = Math.round(8 * d);
        int gap = Math.round(6 * d);

        for (int i = 0; i < availableSlots.size(); i++) {
            final int idx = i;
            String slot = availableSlots.get(i);
            android.widget.LinearLayout row = new android.widget.LinearLayout(requireContext());
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, gap);
            row.setLayoutParams(lp);
            row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.bg_input_field);
            row.setPadding(padH, padV, padH, padV);

            TextView tvSlot = new TextView(requireContext());
            tvSlot.setLayoutParams(new android.widget.LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tvSlot.setText("🕒 " + slot.replace("-", " - "));
            tvSlot.setTextColor(getResources().getColor(R.color.text_primary, null));
            tvSlot.setTextSize(13f);
            tvSlot.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView btnRemove = new TextView(requireContext());
            btnRemove.setText("✕");
            btnRemove.setTextColor(getResources().getColor(R.color.accent_red, null));
            btnRemove.setTextSize(14f);
            btnRemove.setPadding(padH, 0, 0, 0);
            btnRemove.setOnClickListener(v -> {
                availableSlots.remove(idx);
                renderAvailableSlots();
            });

            row.addView(tvSlot);
            row.addView(btnRemove);
            binding.layoutLandlordSlots.addView(row);
        }
    }

    private void setupAddressGeocode() {
        binding.etPostAddress.setOnEditorActionListener((v, actionId, event) -> {
            boolean isEnter = event != null
                    && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER
                    && event.getAction() == android.view.KeyEvent.ACTION_DOWN;
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                    || actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                    || isEnter) {
                String query = binding.etPostAddress.getText() != null
                        ? binding.etPostAddress.getText().toString().trim() : "";
                if (!query.isEmpty()) {
                    geocodeAddress(query);
                }
                return true;
            }
            return false;
        });
    }

    private void geocodeAddress(@NonNull String query) {
        String token = getString(R.string.mapbox_access_token);
        if (token.isEmpty()) return;
        String encoded;
        try {
            encoded = java.net.URLEncoder.encode(query, "UTF-8");
        } catch (Exception e) {
            return;
        }
        String url = "https://api.mapbox.com/geocoding/v5/mapbox.places/" + encoded
                + ".json?country=vn&limit=1&access_token=" + token;
        okhttp3.Request req = new okhttp3.Request.Builder().url(url).build();
        com.avaroom.app.data.remote.RetrofitClient.getHttpClient().newCall(req)
                .enqueue(new okhttp3.Callback() {
                    @Override
                    public void onFailure(@NonNull okhttp3.Call call, @NonNull java.io.IOException e) {
                        if (!isAdded()) return;
                        requireActivity().runOnUiThread(() -> {
                            if (!isAdded() || binding == null) return;
                            Toast.makeText(requireContext(), "Không thể tìm tọa độ địa chỉ", Toast.LENGTH_SHORT).show();
                        });
                    }

                    @Override
                    public void onResponse(@NonNull okhttp3.Call call, @NonNull okhttp3.Response response)
                            throws java.io.IOException {
                        String body = response.body() != null ? response.body().string() : "";
                        if (!isAdded()) return;
                        try {
                            org.json.JSONArray features = new org.json.JSONObject(body).optJSONArray("features");
                            if (features != null && features.length() > 0) {
                                org.json.JSONArray center = features.getJSONObject(0).optJSONArray("center");
                                if (center != null && center.length() >= 2) {
                                    double lng = center.getDouble(0);
                                    double lat = center.getDouble(1);
                                    requireActivity().runOnUiThread(() -> {
                                        if (!isAdded() || binding == null) return;
                                        pinnedLat = lat;
                                        pinnedLng = lng;
                                        if (binding.tvPinCoords != null) {
                                            binding.tvPinCoords.setText(String.format(Locale.US, "%.4f, %.4f", lat, lng));
                                        }
                                        Point p = Point.fromLngLat(lng, lat);
                                        binding.mapPostPin.getMapboxMap().setCamera(
                                                new CameraOptions.Builder().center(p).zoom(15.5).build());
                                        updatePin(p);
                                    });
                                    return;
                                }
                            }
                            requireActivity().runOnUiThread(() -> {
                                if (!isAdded() || binding == null) return;
                                Toast.makeText(requireContext(), "Không tìm thấy vị trí phù hợp trên bản đồ", Toast.LENGTH_SHORT).show();
                            });
                        } catch (Exception ignored) {}
                    }
                });
    }

    private void setupMiniMap() {
        if (binding.mapPostPin == null) return;
        Point initial = Point.fromLngLat(pinnedLng, pinnedLat);
        binding.mapPostPin.getMapboxMap().setCamera(
                new CameraOptions.Builder().center(initial).zoom(14.5).build()
        );
        binding.mapPostPin.getMapboxMap().loadStyle(Style.MAPBOX_STREETS, style -> {
            if (!isAdded() || binding == null) return;
            AnnotationPlugin annotationPlugin = binding.mapPostPin.getPlugin(Plugin.MAPBOX_ANNOTATION_PLUGIN_ID);
            if (annotationPlugin != null) {
                pinAnnotationManager = PointAnnotationManagerKt.createPointAnnotationManager(
                        annotationPlugin, new AnnotationConfig()
                );
                pinBitmap = createPinBitmap();
                updatePin(initial);
            }
        });

        GesturesUtils.addOnMapClickListener(binding.mapPostPin.getMapboxMap(), point -> {
            pinnedLat = point.latitude();
            pinnedLng = point.longitude();
            if (binding != null && binding.tvPinCoords != null) {
                binding.tvPinCoords.setText(String.format(Locale.US, "%.4f, %.4f", pinnedLat, pinnedLng));
            }
            updatePin(point);
            return true;
        });
    }

    private void updatePin(@NonNull Point point) {
        if (pinAnnotationManager == null || pinBitmap == null) return;
        pinAnnotationManager.deleteAll();
        pinAnnotationManager.create(new PointAnnotationOptions()
                .withPoint(point)
                .withIconImage(pinBitmap));
    }

    private Bitmap createPinBitmap() {
        int size = 64;
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.parseColor("#E11D48"));
        canvas.drawCircle(size / 2f, size / 2f, 20f, paint);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(size / 2f, size / 2f, 8f, paint);
        return bmp;
    }

    private void selectRoomType(TextView selected, String roomType) {
        selectedRoomType = roomType;
        TextView[] chips = {
                binding.chipTypeMini,
                binding.chipTypePrivate,
                binding.chipTypeShared,
                binding.chipTypeDorm,
                binding.chipTypeHouse
        };
        for (TextView chip : chips) {
            boolean active = chip == selected;
            chip.setBackgroundResource(active ? R.drawable.bg_button_primary : R.drawable.bg_chip_pill);
            chip.setTextColor(getResources().getColor(active ? R.color.bg_white : R.color.text_primary, null));
        }
        boolean isShared = "SHARED_ROOM".equals(roomType) || "DORMITORY".equals(roomType);
        binding.layoutGenderRequirement.setVisibility(isShared ? View.VISIBLE : View.GONE);
        if (!isShared) {
            selectedGenderRequirement = "ANY";
            binding.spGenderRequirement.setSelection(0);
        }
    }

    @Nullable
    private Bundle buildStep1Bundle() {
        String title = binding.etPostTitle.getText().toString().trim();
        String fullAddress = binding.etPostAddress.getText().toString().trim();
        String priceRaw = binding.etPostPrice.getText().toString().replaceAll("[^0-9]", "");
        String areaRaw = binding.etPostArea.getText().toString().replaceAll("[^0-9.]", "");

        if (title.isEmpty() || fullAddress.isEmpty() || priceRaw.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng nhập tiêu đề, địa chỉ và giá thuê", Toast.LENGTH_SHORT).show();
            return null;
        }

        long price;
        double area;
        try {
            price = Long.parseLong(priceRaw);
            area = areaRaw.isEmpty() ? 20.0 : Double.parseDouble(areaRaw);
        } catch (NumberFormatException e) {
            Toast.makeText(requireContext(), "Giá thuê hoặc diện tích không hợp lệ", Toast.LENGTH_SHORT).show();
            return null;
        }
        if (price <= 0 || area <= 0) {
            Toast.makeText(requireContext(), "Giá thuê và diện tích phải lớn hơn 0", Toast.LENGTH_SHORT).show();
            return null;
        }
        String[] rawParts = fullAddress.split(",");
        java.util.List<String> parts = new java.util.ArrayList<>();
        for (String p : rawParts) {
            String trimmed = p.trim();
            if (!trimmed.isEmpty()) parts.add(trimmed);
        }
        String streetAddress;
        String district;
        String province = "TP. Hồ Chí Minh";
        if (parts.size() >= 3) {
            province = parts.get(parts.size() - 1);
            district = parts.get(parts.size() - 2);
            streetAddress = android.text.TextUtils.join(", ", parts.subList(0, parts.size() - 2));
        } else if (parts.size() == 2) {
            streetAddress = parts.get(0);
            district = parts.get(1);
        } else {
            streetAddress = fullAddress.trim();
            district = "Khác";
        }

        Bundle args = new Bundle();
        args.putString("title", title);
        args.putString("street_address", streetAddress);
        args.putString("district", district);
        args.putString("province", province);
        args.putLong("price", price);
        args.putDouble("area_sqm", area);
        args.putString("room_type", selectedRoomType);
        args.putString("gender_requirement", selectedGenderRequirement);
        if (!selectedLifestyleTags.isEmpty()) {
            args.putStringArrayList("lifestyle_tags", new java.util.ArrayList<>(selectedLifestyleTags));
        }
        args.putDouble("latitude", pinnedLat);
        args.putDouble("longitude", pinnedLng);
        putOptionalLong(args, "deposit", binding.etPostDeposit);
        putOptionalLong(args, "electricity_cost", binding.etPostElectricity);
        putOptionalLong(args, "water_cost", binding.etPostWater);
        putOptionalLong(args, "internet_cost", binding.etPostInternet);
        putOptionalLong(args, "parking_fee", binding.etPostParking);
        if (!availableSlots.isEmpty()) {
            args.putStringArrayList("available_slots", new java.util.ArrayList<>(availableSlots));
        }
        return args;
    }

    private void putOptionalLong(Bundle args, String key, @Nullable android.widget.EditText field) {
        if (field == null || field.getText() == null) return;
        String raw = field.getText().toString().replaceAll("[^0-9]", "");
        if (raw.isEmpty()) return;
        try {
            args.putLong(key, Long.parseLong(raw));
        } catch (NumberFormatException ignored) {}
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        pinAnnotationManager = null;
        pinBitmap = null;
        binding = null;
    }
}
