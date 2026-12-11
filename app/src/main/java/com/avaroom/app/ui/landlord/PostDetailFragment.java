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
    private TextView tvStatusBadge, tvCode, tvPostDetailAmenities;
    private TextView tvPostTypeChip, tvPostStatusChip, tvPostDeposit, tvPostSpecType, tvPostSpecStatus;
    private TextView tvPostElectricity, tvPostWater, tvPostInternet, tvPostParking, tvPostDescription, tvPhotoCount;
    private android.widget.ImageView ivHero;
    private View hsvPhotos;
    private LinearLayout layoutPhotos;
    private EditText etEditTitle, etEditPrice, etEditDeposit, etEditElectricity, etEditWater, etEditInternet, etEditParking, etEditDesc;
    private android.widget.Spinner spEditStatus;
    private View layoutEditAmenities;
    private android.widget.CheckBox cbEditWifi, cbEditAc, cbEditBath, cbEditKitchen, cbEditParking, cbEditSecurity;
    private android.widget.Button btnEditAction, btnCancelEdit;
    private boolean isEditMode = false;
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
        tvPostDetailAmenities = view.findViewById(R.id.tv_post_detail_amenities);
        tvPostTypeChip = view.findViewById(R.id.tv_post_type_chip);
        tvPostStatusChip = view.findViewById(R.id.tv_post_status_chip);
        tvPostDeposit = view.findViewById(R.id.tv_post_deposit);
        tvPostSpecType = view.findViewById(R.id.tv_post_spec_type);
        tvPostSpecStatus = view.findViewById(R.id.tv_post_spec_status);
        tvPostElectricity = view.findViewById(R.id.tv_post_electricity);
        tvPostWater = view.findViewById(R.id.tv_post_water);
        tvPostInternet = view.findViewById(R.id.tv_post_internet);
        tvPostParking = view.findViewById(R.id.tv_post_parking);
        tvPostDescription = view.findViewById(R.id.tv_post_description);
        tvPhotoCount = view.findViewById(R.id.tv_post_photo_count);
        ivHero = view.findViewById(R.id.iv_post_hero);
        hsvPhotos = view.findViewById(R.id.hsv_post_detail_photos);
        layoutPhotos = view.findViewById(R.id.layout_post_detail_photos);
        etEditTitle = view.findViewById(R.id.et_post_edit_title);
        etEditPrice = view.findViewById(R.id.et_post_edit_price);
        etEditDeposit = view.findViewById(R.id.et_post_edit_deposit);
        etEditElectricity = view.findViewById(R.id.et_post_edit_electricity);
        etEditWater = view.findViewById(R.id.et_post_edit_water);
        etEditInternet = view.findViewById(R.id.et_post_edit_internet);
        etEditParking = view.findViewById(R.id.et_post_edit_parking);
        etEditDesc = view.findViewById(R.id.et_post_edit_description);
        spEditStatus = view.findViewById(R.id.sp_post_edit_status);
        layoutEditAmenities = view.findViewById(R.id.layout_post_edit_amenities);
        cbEditWifi = view.findViewById(R.id.cb_edit_wifi);
        cbEditAc = view.findViewById(R.id.cb_edit_ac);
        cbEditBath = view.findViewById(R.id.cb_edit_bath);
        cbEditKitchen = view.findViewById(R.id.cb_edit_kitchen);
        cbEditParking = view.findViewById(R.id.cb_edit_parking);
        cbEditSecurity = view.findViewById(R.id.cb_edit_security);
        btnEditAction = view.findViewById(R.id.btn_edit_post_action);
        btnCancelEdit = view.findViewById(R.id.btn_cancel_edit_post);

        if (spEditStatus != null) {
            spEditStatus.setAdapter(new android.widget.ArrayAdapter<>(requireContext(),
                    android.R.layout.simple_spinner_dropdown_item, new String[]{"Còn phòng", "Đã cho thuê", "Đang ẩn"}));
        }

        if (getArguments() != null) {
            roomId = getArguments().getLong("room_id", -1L);
        }

        if (btnEditAction != null) {
            btnEditAction.setOnClickListener(v -> {
                if (!isEditMode) {
                    setEditMode(true);
                } else {
                    saveInlineEdits();
                }
            });
        }
        if (btnCancelEdit != null) {
            btnCancelEdit.setOnClickListener(v -> setEditMode(false));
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
        String statusText = com.avaroom.app.utils.RoomActionHelper.formatRoomStatus(room.getStatus());
        String typeText = com.avaroom.app.utils.RoomActionHelper.formatRoomType(room.getRoomType());
        NumberFormat nf = NumberFormat.getNumberInstance(new Locale("vi", "VN"));

        if (tvStatusBadge != null) tvStatusBadge.setText(statusText);
        if (tvCode != null) tvCode.setText("#AVR-" + room.getId());
        if (tvPostTypeChip != null) tvPostTypeChip.setText(typeText);
        if (tvPostStatusChip != null) tvPostStatusChip.setText(statusText);
        if (tvDetailTitle != null) tvDetailTitle.setText(room.getTitle());
        if (tvDetailAddress != null && room.getAddress() != null) {
            tvDetailAddress.setText("📍 " + room.getAddress());
        }
        if (tvDetailPrice != null) tvDetailPrice.setText(nf.format(room.getPrice()));
        if (tvPostDeposit != null) {
            Long dep = room.getDeposit();
            tvPostDeposit.setText(dep != null && dep > 0
                    ? "Tiền cọc: " + nf.format(dep) + " đ"
                    : "Tiền cọc: Không cọc / Thỏa thuận");
        }
        if (tvDetailAreaType != null) tvDetailAreaType.setText(room.getFormattedArea());
        if (tvPostSpecType != null) tvPostSpecType.setText(typeText);
        if (tvPostSpecStatus != null) tvPostSpecStatus.setText(statusText);
        if (tvPostElectricity != null) tvPostElectricity.setText(formatOptionalCost(nf, room.getElectricityCost(), "Thỏa thuận"));
        if (tvPostWater != null) tvPostWater.setText(formatOptionalCost(nf, room.getWaterCost(), "Thỏa thuận"));
        if (tvPostInternet != null) tvPostInternet.setText(formatOptionalCost(nf, room.getInternetCost(), "Miễn phí"));
        if (tvPostParking != null) tvPostParking.setText(formatOptionalCost(nf, room.getParkingFee(), "Miễn phí"));
        if (tvPostDescription != null) {
            String desc = room.getDescription();
            tvPostDescription.setText(desc != null && !desc.trim().isEmpty() ? desc.trim() : "Chưa có mô tả chi tiết.");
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

        java.util.List<String> urls = room.getImageUrls();
        if ((urls == null || urls.isEmpty()) && room.getThumbnailUrl() != null) {
            urls = java.util.Collections.singletonList(room.getThumbnailUrl());
        }
        int totalPhotos = (urls != null && !urls.isEmpty()) ? urls.size() : 1;
        if (tvPhotoCount != null) tvPhotoCount.setText("🖼️ 1 / " + totalPhotos);
        if (ivHero != null && urls != null && !urls.isEmpty()) {
            com.bumptech.glide.Glide.with(this).load(urls.get(0)).placeholder(R.drawable.student_img_room_1).centerCrop().into(ivHero);
        }
        if (hsvPhotos != null && layoutPhotos != null) {
            layoutPhotos.removeAllViews();
            if (urls != null && urls.size() > 1) {
                hsvPhotos.setVisibility(View.VISIBLE);
                int w = Math.round(72 * getResources().getDisplayMetrics().density);
                int h = Math.round(54 * getResources().getDisplayMetrics().density);
                int gap = Math.round(8 * getResources().getDisplayMetrics().density);
                for (int i = 0; i < urls.size(); i++) {
                    final int idx = i;
                    final String u = urls.get(i);
                    if (u == null || u.trim().isEmpty()) continue;
                    android.widget.ImageView iv = new android.widget.ImageView(requireContext());
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
                    lp.setMarginEnd(gap);
                    iv.setLayoutParams(lp);
                    iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
                    com.bumptech.glide.Glide.with(this).load(u).centerCrop().into(iv);
                    iv.setOnClickListener(v -> {
                        if (ivHero != null) com.bumptech.glide.Glide.with(this).load(u).centerCrop().into(ivHero);
                        if (tvPhotoCount != null) tvPhotoCount.setText("🖼️ " + (idx + 1) + " / " + totalPhotos);
                    });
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

    private void setEditMode(boolean editing) {
        isEditMode = editing;
        int viewVis = editing ? View.GONE : View.VISIBLE;
        int editVis = editing ? View.VISIBLE : View.GONE;

        if (tvDetailTitle != null) tvDetailTitle.setVisibility(viewVis);
        if (tvDetailPrice != null) tvDetailPrice.setVisibility(viewVis);
        if (tvPostDeposit != null) tvPostDeposit.setVisibility(viewVis);
        if (tvPostElectricity != null) tvPostElectricity.setVisibility(viewVis);
        if (tvPostWater != null) tvPostWater.setVisibility(viewVis);
        if (tvPostInternet != null) tvPostInternet.setVisibility(viewVis);
        if (tvPostParking != null) tvPostParking.setVisibility(viewVis);
        if (tvPostDetailAmenities != null) tvPostDetailAmenities.setVisibility(viewVis);
        if (tvPostDescription != null) tvPostDescription.setVisibility(viewVis);

        if (etEditTitle != null) etEditTitle.setVisibility(editVis);
        if (spEditStatus != null) spEditStatus.setVisibility(editVis);
        if (etEditPrice != null) etEditPrice.setVisibility(editVis);
        if (etEditDeposit != null) etEditDeposit.setVisibility(editVis);
        if (etEditElectricity != null) etEditElectricity.setVisibility(editVis);
        if (etEditWater != null) etEditWater.setVisibility(editVis);
        if (etEditInternet != null) etEditInternet.setVisibility(editVis);
        if (etEditParking != null) etEditParking.setVisibility(editVis);
        if (layoutEditAmenities != null) layoutEditAmenities.setVisibility(editVis);
        if (etEditDesc != null) etEditDesc.setVisibility(editVis);
        if (btnCancelEdit != null) btnCancelEdit.setVisibility(editVis);
        if (btnEditAction != null) {
            btnEditAction.setText(editing ? "💾 Lưu thay đổi" : "✏️ Cập nhật / Sửa thông tin phòng");
        }

        if (editing && currentRoom != null) {
            if (etEditTitle != null) etEditTitle.setText(currentRoom.getTitle() != null ? currentRoom.getTitle() : "");
            if (etEditPrice != null) etEditPrice.setText(String.valueOf(currentRoom.getPrice()));
            if (etEditDeposit != null) etEditDeposit.setText(currentRoom.getDeposit() != null ? String.valueOf(currentRoom.getDeposit()) : "0");
            if (etEditElectricity != null) etEditElectricity.setText(currentRoom.getElectricityCost() != null ? String.valueOf(currentRoom.getElectricityCost()) : "0");
            if (etEditWater != null) etEditWater.setText(currentRoom.getWaterCost() != null ? String.valueOf(currentRoom.getWaterCost()) : "0");
            if (etEditInternet != null) etEditInternet.setText(currentRoom.getInternetCost() != null ? String.valueOf(currentRoom.getInternetCost()) : "0");
            if (etEditParking != null) etEditParking.setText(currentRoom.getParkingFee() != null ? String.valueOf(currentRoom.getParkingFee()) : "0");
            if (etEditDesc != null) etEditDesc.setText(currentRoom.getDescription() != null ? currentRoom.getDescription() : "");
            if (cbEditWifi != null) cbEditWifi.setChecked(currentRoom.isHasWifi());
            if (cbEditAc != null) cbEditAc.setChecked(currentRoom.isHasAc());
            if (cbEditBath != null) cbEditBath.setChecked(currentRoom.isHasPrivateBathroom());
            if (cbEditKitchen != null) cbEditKitchen.setChecked(currentRoom.isHasKitchen());
            if (cbEditParking != null) cbEditParking.setChecked(currentRoom.isHasParking());
            if (cbEditSecurity != null) cbEditSecurity.setChecked(currentRoom.isHasSecurity());
            if (spEditStatus != null && currentRoom.getStatus() != null) {
                String[] keys = {"AVAILABLE", "RENTED", "HIDDEN"};
                for (int i = 0; i < keys.length; i++) {
                    if (keys[i].equalsIgnoreCase(currentRoom.getStatus())) {
                        spEditStatus.setSelection(i);
                        break;
                    }
                }
            }
        }
    }

    private void saveInlineEdits() {
        String newTitle = etEditTitle != null ? etEditTitle.getText().toString().trim() : "";
        String priceRaw = etEditPrice != null ? etEditPrice.getText().toString().replaceAll("[^0-9]", "") : "";
        String newDesc = etEditDesc != null ? etEditDesc.getText().toString().trim() : "";
        if (newTitle.isEmpty() || priceRaw.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng nhập tiêu đề và giá hợp lệ", Toast.LENGTH_SHORT).show();
            return;
        }
        long newPrice;
        try {
            newPrice = Long.parseLong(priceRaw);
        } catch (NumberFormatException e) {
            Toast.makeText(requireContext(), "Giá thuê không hợp lệ", Toast.LENGTH_SHORT).show();
            return;
        }
        if (newPrice <= 0) {
            Toast.makeText(requireContext(), "Giá thuê phải lớn hơn 0", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] statusKeys = {"AVAILABLE", "RENTED", "HIDDEN"};
        String newStatus = spEditStatus != null ? statusKeys[spEditStatus.getSelectedItemPosition()] : "AVAILABLE";

        Map<String, Object> extra = new HashMap<>();
        if (etEditDeposit != null) putCostIfValid(extra, "deposit", etEditDeposit);
        if (etEditElectricity != null) putCostIfValid(extra, "electricity_cost", etEditElectricity);
        if (etEditWater != null) putCostIfValid(extra, "water_cost", etEditWater);
        if (etEditInternet != null) putCostIfValid(extra, "internet_cost", etEditInternet);
        if (etEditParking != null) putCostIfValid(extra, "parking_fee", etEditParking);
        if (cbEditWifi != null) extra.put("has_wifi", cbEditWifi.isChecked());
        if (cbEditAc != null) extra.put("has_ac", cbEditAc.isChecked());
        if (cbEditBath != null) extra.put("has_private_bathroom", cbEditBath.isChecked());
        if (cbEditKitchen != null) extra.put("has_kitchen", cbEditKitchen.isChecked());
        if (cbEditParking != null) extra.put("has_parking", cbEditParking.isChecked());
        if (cbEditSecurity != null) extra.put("has_security", cbEditSecurity.isChecked());

        java.util.List<String> slots = currentRoom != null && currentRoom.getAvailableSlots() != null
                ? currentRoom.getAvailableSlots() : new java.util.ArrayList<>();
        String gender = currentRoom != null && currentRoom.getGenderRequirement() != null
                ? currentRoom.getGenderRequirement() : "ANY";
        java.util.List<String> tags = currentRoom != null && currentRoom.getLifestyleTags() != null
                ? currentRoom.getLifestyleTags() : new java.util.ArrayList<>();

        setEditMode(false);
        updateRoomOnServer(newTitle, newPrice, newDesc, newStatus, slots, gender, tags, extra);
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
        tvPostDetailAmenities = null;
        tvPostTypeChip = null;
        tvPostStatusChip = null;
        tvPostDeposit = null;
        tvPostSpecType = null;
        tvPostSpecStatus = null;
        tvPostElectricity = null;
        tvPostWater = null;
        tvPostInternet = null;
        tvPostParking = null;
        tvPostDescription = null;
        tvPhotoCount = null;
        ivHero = null;
        hsvPhotos = null;
        layoutPhotos = null;
    }
}
