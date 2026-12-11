package com.avaroom.app.ui.landlord;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.RoomResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.utils.TokenManager;
import java.text.NumberFormat;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PostDetailFragment extends Fragment {

    private TextView tvDetailTitle, tvDetailAddress, tvDetailPrice, tvDetailAreaType;
    private TextView tvStatusBadge, tvCode, tvPostDetailFees, tvPostDetailAmenities;
    private View hsvPhotos;
    private LinearLayout layoutPhotos;
    private long roomId = -1L;
    private RoomResponse currentRoom;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_post_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        View btnBack = view.findViewById(R.id.btn_back_post_detail);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        }

        tvDetailTitle = view.findViewById(R.id.tv_detail_title);
        tvDetailAddress = view.findViewById(R.id.tv_detail_address);
        tvDetailPrice = view.findViewById(R.id.tv_detail_price);
        tvDetailAreaType = view.findViewById(R.id.tv_detail_area_type);
        tvStatusBadge = view.findViewById(R.id.tv_post_detail_status_badge);
        tvCode = view.findViewById(R.id.tv_post_detail_code);
        tvPostDetailFees = view.findViewById(R.id.tv_post_detail_fees);
        tvPostDetailAmenities = view.findViewById(R.id.tv_post_detail_amenities);
        hsvPhotos = view.findViewById(R.id.hsv_post_detail_photos);
        layoutPhotos = view.findViewById(R.id.layout_post_detail_photos);
        View btnEditAction = view.findViewById(R.id.btn_edit_post_action);

        if (getArguments() != null) {
            roomId = getArguments().getLong("room_id", -1L);
        }

        if (btnEditAction != null) {
            btnEditAction.setOnClickListener(v -> showEditDialog());
        }

        if (roomId > 0) {
            loadRoomDetail();
        } else {
            Toast.makeText(requireContext(), "Không tìm thấy mã phòng", Toast.LENGTH_SHORT).show();
        }
    }

    private void loadRoomDetail() {
        RetrofitClient.getApiService().getRoomById(null, roomId).enqueue(new Callback<ApiResponse<RoomResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<RoomResponse>> call,
                                   @NonNull Response<ApiResponse<RoomResponse>> response) {
                if (!isAdded()) return;
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                        && response.body().getData() != null) {
                    currentRoom = response.body().getData();
                    bindRoom(currentRoom);
                } else {
                    String msg = (response.body() != null && response.body().getMessage() != null)
                            ? response.body().getMessage()
                            : "Không thể tải chi tiết phòng (" + response.code() + ")";
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<RoomResponse>> call, @NonNull Throwable t) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void bindRoom(RoomResponse room) {
        if (tvStatusBadge != null) {
            tvStatusBadge.setText(com.avaroom.app.utils.RoomActionHelper.formatRoomStatus(room.getStatus()));
        }
        if (tvCode != null) {
            tvCode.setText("AVR-" + room.getId());
        }
        if (tvDetailTitle != null) tvDetailTitle.setText(room.getTitle());
        if (tvDetailAddress != null && room.getAddress() != null) tvDetailAddress.setText(room.getAddress());
        if (tvDetailPrice != null) tvDetailPrice.setText(formatPrice(room.getPrice()));
        if (tvDetailAreaType != null) {
            tvDetailAreaType.setText(room.getArea() + " m² • " + com.avaroom.app.utils.RoomActionHelper.formatRoomType(room.getRoomType()));
        }
        if (tvPostDetailFees != null) {
            NumberFormat nf = NumberFormat.getNumberInstance(new Locale("vi", "VN"));
            String fees = "• Tiền cọc: " + formatOptionalCost(nf, room.getDeposit(), "Thỏa thuận")
                    + "\n• Điện: " + formatOptionalCost(nf, room.getElectricityCost(), "Thỏa thuận")
                    + "\n• Nước: " + formatOptionalCost(nf, room.getWaterCost(), "Thỏa thuận")
                    + "\n• Internet: " + formatOptionalCost(nf, room.getInternetCost(), "Miễn phí")
                    + "\n• Gửi xe: " + formatOptionalCost(nf, room.getParkingFee(), "Miễn phí");
            tvPostDetailFees.setText(fees);
        }
        if (tvPostDetailAmenities != null) {
            java.util.List<String> items = new java.util.ArrayList<>();
            if (room.isHasWifi()) items.add("• WiFi");
            if (room.isHasAc()) items.add("• Điều hòa");
            if (room.isHasPrivateBathroom()) items.add("• WC riêng");
            if (room.isHasKitchen()) items.add("• Bếp nấu");
            if (room.isHasParking()) items.add("• Giữ xe");
            if (room.isHasSecurity()) items.add("• An ninh 24/7");
            tvPostDetailAmenities.setText(items.isEmpty() ? "Chưa chọn tiện ích" : android.text.TextUtils.join("   ", items));
        }
        if (hsvPhotos != null && layoutPhotos != null) {
            java.util.List<String> urls = room.getImageUrls();
            if ((urls == null || urls.isEmpty()) && room.getThumbnailUrl() != null) {
                urls = java.util.Collections.singletonList(room.getThumbnailUrl());
            }
            layoutPhotos.removeAllViews();
            if (urls != null && !urls.isEmpty()) {
                hsvPhotos.setVisibility(View.VISIBLE);
                int w = Math.round(112 * getResources().getDisplayMetrics().density);
                int h = Math.round(84 * getResources().getDisplayMetrics().density);
                int gap = Math.round(8 * getResources().getDisplayMetrics().density);
                for (String u : urls) {
                    if (u == null || u.trim().isEmpty()) continue;
                    android.widget.ImageView iv = new android.widget.ImageView(requireContext());
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
                    lp.setMarginEnd(gap);
                    iv.setLayoutParams(lp);
                    iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
                    com.bumptech.glide.Glide.with(this).load(u).centerCrop().into(iv);
                    layoutPhotos.addView(iv);
                }
            } else {
                hsvPhotos.setVisibility(View.GONE);
            }
        }
    }

    private String formatOptionalCost(NumberFormat nf, @Nullable Long value, String fallback) {
        return (value != null && value > 0) ? nf.format(value) + " đ" : fallback;
    }

    private String formatPrice(long price) {
        return NumberFormat.getNumberInstance(new Locale("vi", "VN")).format(price) + " đ/th";
    }

    private void showEditDialog() {
        if (getContext() == null || roomId <= 0) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("Chỉnh sửa thông tin phòng trọ");

        android.widget.ScrollView scrollView = new android.widget.ScrollView(getContext());
        LinearLayout layout = new LinearLayout(getContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 32, 48, 32);
        scrollView.addView(layout);

        final EditText inputTitle = new EditText(getContext());
        inputTitle.setHint("Tiêu đề phòng trọ");
        if (currentRoom != null && currentRoom.getTitle() != null) {
            inputTitle.setText(currentRoom.getTitle());
        } else if (tvDetailTitle != null) {
            inputTitle.setText(tvDetailTitle.getText().toString());
        }
        layout.addView(inputTitle);

        final EditText inputPrice = new EditText(getContext());
        inputPrice.setHint("Giá thuê (VNĐ/tháng)");
        inputPrice.setInputType(InputType.TYPE_CLASS_NUMBER);
        if (currentRoom != null) {
            inputPrice.setText(String.valueOf(currentRoom.getPrice()));
        }
        layout.addView(inputPrice);

        final EditText inputDesc = new EditText(getContext());
        inputDesc.setHint("Mô tả phòng trọ");
        inputDesc.setMinLines(2);
        if (currentRoom != null && currentRoom.getDescription() != null) {
            inputDesc.setText(currentRoom.getDescription());
        }
        layout.addView(inputDesc);

        final String[] statusKeys = {"AVAILABLE", "RENTED", "HIDDEN"};
        final String[] statusLabels = {"Còn phòng", "Đã cho thuê", "Đang ẩn"};
        final android.widget.Spinner spStatus = new android.widget.Spinner(getContext());
        spStatus.setAdapter(new android.widget.ArrayAdapter<>(getContext(),
                android.R.layout.simple_spinner_dropdown_item, statusLabels));
        if (currentRoom != null && currentRoom.getStatus() != null) {
            for (int i = 0; i < statusKeys.length; i++) {
                if (statusKeys[i].equalsIgnoreCase(currentRoom.getStatus())) {
                    spStatus.setSelection(i);
                    break;
                }
            }
        }
        layout.addView(spStatus);

        final EditText inputDeposit = addCostEditText(layout, "Tiền cọc (VNĐ)", currentRoom != null ? currentRoom.getDeposit() : null);
        final EditText inputElectricity = addCostEditText(layout, "Giá điện (VNĐ)", currentRoom != null ? currentRoom.getElectricityCost() : null);
        final EditText inputWater = addCostEditText(layout, "Giá nước (VNĐ)", currentRoom != null ? currentRoom.getWaterCost() : null);
        final EditText inputInternet = addCostEditText(layout, "Phí Internet (VNĐ)", currentRoom != null ? currentRoom.getInternetCost() : null);
        final EditText inputParking = addCostEditText(layout, "Phí gửi xe (VNĐ)", currentRoom != null ? currentRoom.getParkingFee() : null);

        android.widget.TextView tvAmenityLabel = new android.widget.TextView(getContext());
        tvAmenityLabel.setText("Tiện ích phòng");
        tvAmenityLabel.setPadding(0, 16, 0, 4);
        layout.addView(tvAmenityLabel);
        final android.widget.CheckBox cbWifi = addAmenityBox(layout, "WiFi", currentRoom != null && currentRoom.isHasWifi());
        final android.widget.CheckBox cbAc = addAmenityBox(layout, "Điều hòa", currentRoom != null && currentRoom.isHasAc());
        final android.widget.CheckBox cbBath = addAmenityBox(layout, "WC riêng", currentRoom != null && currentRoom.isHasPrivateBathroom());
        final android.widget.CheckBox cbKitchen = addAmenityBox(layout, "Khu bếp", currentRoom != null && currentRoom.isHasKitchen());
        final android.widget.CheckBox cbParking = addAmenityBox(layout, "Chỗ gửi xe", currentRoom != null && currentRoom.isHasParking());
        final android.widget.CheckBox cbSecurity = addAmenityBox(layout, "An ninh 24/7", currentRoom != null && currentRoom.isHasSecurity());

        final EditText inputSlots = new EditText(getContext());
        inputSlots.setHint("Khung giờ rảnh (VD: 09:00-10:00, 14:00-16:00)");
        if (currentRoom != null && currentRoom.getAvailableSlots() != null && !currentRoom.getAvailableSlots().isEmpty()) {
            inputSlots.setText(android.text.TextUtils.join(", ", currentRoom.getAvailableSlots()));
        }
        layout.addView(inputSlots);

        final String[] genderKeys = {"ANY", "MALE", "FEMALE"};
        final String[] genderLabels = {"Giới tính: Không yêu cầu", "Giới tính: Chỉ Nam", "Giới tính: Chỉ Nữ"};
        final android.widget.Spinner spGender = new android.widget.Spinner(getContext());
        spGender.setAdapter(new android.widget.ArrayAdapter<>(getContext(),
                android.R.layout.simple_spinner_dropdown_item, genderLabels));
        if (currentRoom != null && currentRoom.getGenderRequirement() != null) {
            for (int i = 0; i < genderKeys.length; i++) {
                if (genderKeys[i].equalsIgnoreCase(currentRoom.getGenderRequirement())) {
                    spGender.setSelection(i);
                    break;
                }
            }
        }
        layout.addView(spGender);

        android.widget.TextView tvTagsLabel = new android.widget.TextView(getContext());
        tvTagsLabel.setText("Thói quen & quy định phòng");
        tvTagsLabel.setPadding(0, 16, 0, 4);
        layout.addView(tvTagsLabel);

        final java.util.List<android.widget.CheckBox> tagBoxes = new java.util.ArrayList<>();
        java.util.Set<String> existingTags = new java.util.HashSet<>();
        if (currentRoom != null && currentRoom.getLifestyleTags() != null) {
            for (String t : currentRoom.getLifestyleTags()) {
                if (t != null) existingTags.add(t.trim().toLowerCase(Locale.ROOT));
            }
        }
        for (String tag : com.avaroom.app.ui.student.StudentPreferencesDialog.HABIT_PRESETS) {
            android.widget.CheckBox cb = new android.widget.CheckBox(getContext());
            cb.setText(tag);
            cb.setChecked(existingTags.contains(tag.toLowerCase(Locale.ROOT)));
            layout.addView(cb);
            tagBoxes.add(cb);
        }

        builder.setView(scrollView);

        builder.setPositiveButton("Lưu", (dialog, which) -> {
            String newTitle = inputTitle.getText().toString().trim();
            String priceRaw = inputPrice.getText().toString().replaceAll("[^0-9]", "");
            String newDesc = inputDesc.getText().toString().trim();
            String newStatus = statusKeys[spStatus.getSelectedItemPosition()];
            String newGender = genderKeys[spGender.getSelectedItemPosition()];
            java.util.List<String> newSlots = new java.util.ArrayList<>();
            String rawSlots = inputSlots.getText().toString().trim();
            if (!rawSlots.isEmpty()) {
                for (String part : rawSlots.split(",")) {
                    String s = part.trim();
                    if (!s.isEmpty()) newSlots.add(s);
                }
            }
            java.util.List<String> newTags = new java.util.ArrayList<>();
            for (android.widget.CheckBox cb : tagBoxes) {
                if (cb.isChecked()) newTags.add(cb.getText().toString());
            }
            if (newTitle.isEmpty() || priceRaw.isEmpty()) {
                Toast.makeText(requireContext(), "Vui lòng nhập tiêu đề và giá hợp lệ", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                long newPrice = Long.parseLong(priceRaw);
                if (newPrice <= 0) {
                    Toast.makeText(requireContext(), "Giá thuê phải lớn hơn 0", Toast.LENGTH_SHORT).show();
                    return;
                }
                Map<String, Object> extra = new HashMap<>();
                putCostIfValid(extra, "deposit", inputDeposit);
                putCostIfValid(extra, "electricity_cost", inputElectricity);
                putCostIfValid(extra, "water_cost", inputWater);
                putCostIfValid(extra, "internet_cost", inputInternet);
                putCostIfValid(extra, "parking_fee", inputParking);
                extra.put("has_wifi", cbWifi.isChecked());
                extra.put("has_ac", cbAc.isChecked());
                extra.put("has_private_bathroom", cbBath.isChecked());
                extra.put("has_kitchen", cbKitchen.isChecked());
                extra.put("has_parking", cbParking.isChecked());
                extra.put("has_security", cbSecurity.isChecked());
                updateRoomOnServer(newTitle, newPrice, newDesc, newStatus, newSlots, newGender, newTags, extra);
            } catch (NumberFormatException e) {
                Toast.makeText(requireContext(), "Giá thuê không hợp lệ", Toast.LENGTH_SHORT).show();
            }
        });

        builder.setNegativeButton("Hủy", (dialog, which) -> dialog.cancel());
        builder.show();
    }

    private EditText addCostEditText(LinearLayout parent, String hint, @Nullable Long value) {
        EditText et = new EditText(requireContext());
        et.setHint(hint);
        et.setInputType(InputType.TYPE_CLASS_NUMBER);
        if (value != null && value >= 0) et.setText(String.valueOf(value));
        parent.addView(et);
        return et;
    }

    private android.widget.CheckBox addAmenityBox(LinearLayout parent, String label, boolean checked) {
        android.widget.CheckBox cb = new android.widget.CheckBox(requireContext());
        cb.setText(label);
        cb.setChecked(checked);
        parent.addView(cb);
        return cb;
    }

    private void putCostIfValid(Map<String, Object> body, String key, EditText et) {
        String raw = et.getText() != null ? et.getText().toString().replaceAll("[^0-9]", "") : "";
        body.put(key, raw.isEmpty() ? 0L : Long.parseLong(raw));
    }

    private void updateRoomOnServer(String newTitle, long newPrice, String newDesc, String newStatus,
                                    java.util.List<String> newSlots, String newGender,
                                    java.util.List<String> newTags, Map<String, Object> extraFields) {
        String token = TokenManager.getToken(requireContext());
        if (token == null) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập lại", Toast.LENGTH_SHORT).show();
            return;
        }

        Map<String, Object> body = new HashMap<>();
        body.put("title", newTitle);
        body.put("price", newPrice);
        body.put("description", newDesc);
        body.put("room_status", newStatus);
        body.put("available_slots", newSlots);
        body.put("gender_requirement", newGender);
        body.put("lifestyle_tags", newTags);
        if (extraFields != null) body.putAll(extraFields);

        RetrofitClient.getApiService().updateRoom(token, roomId, body).enqueue(new Callback<ApiResponse<RoomResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<RoomResponse>> call,
                                   @NonNull Response<ApiResponse<RoomResponse>> response) {
                if (!isAdded()) return;
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    loadRoomDetail();
                    Toast.makeText(requireContext(), "Cập nhật thông tin phòng trọ thành công!", Toast.LENGTH_SHORT).show();
                } else {
                    String msg = (response.body() != null && response.body().getMessage() != null)
                            ? response.body().getMessage()
                            : "Cập nhật thất bại (" + response.code() + ")";
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<RoomResponse>> call, @NonNull Throwable t) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        tvDetailTitle = null;
        tvDetailAddress = null;
        tvDetailPrice = null;
        tvDetailAreaType = null;
        tvStatusBadge = null;
        tvCode = null;
        tvPostDetailFees = null;
        tvPostDetailAmenities = null;
        hsvPhotos = null;
        layoutPhotos = null;
    }
}
