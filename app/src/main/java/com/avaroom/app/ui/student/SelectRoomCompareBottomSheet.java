package com.avaroom.app.ui.student;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.RoomResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.utils.RoomCompareHelper;
import com.avaroom.app.utils.TokenManager;
import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * BottomSheet chọn phòng thứ 2 để so sánh (ưu tiên Phòng đã lưu, kèm danh sách phòng hiện có và lọc nhanh).
 */
public class SelectRoomCompareBottomSheet extends BottomSheetDialogFragment {

    private static final String ARG_EXCLUDE_ROOM_ID = "exclude_room_id";

    public interface OnRoomSelectedListener {
        void onRoomSelected(@NonNull RoomResponse room);
    }

    private long excludeRoomId = -1L;
    private OnRoomSelectedListener listener;
    private final Map<Long, RoomResponse> uniqueRooms = new LinkedHashMap<>();
    private final Map<Long, Boolean> savedFlags = new HashMap<>();

    private LinearLayout listContainer;
    private ProgressBar progressBar;
    private TextView tvEmpty;
    private String currentQuery = "";

    public static SelectRoomCompareBottomSheet newInstance(long excludeRoomId) {
        SelectRoomCompareBottomSheet sheet = new SelectRoomCompareBottomSheet();
        Bundle args = new Bundle();
        args.putLong(ARG_EXCLUDE_ROOM_ID, excludeRoomId);
        sheet.setArguments(args);
        return sheet;
    }

    public void setOnRoomSelectedListener(@Nullable OnRoomSelectedListener listener) {
        this.listener = listener;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            excludeRoomId = getArguments().getLong(ARG_EXCLUDE_ROOM_ID, -1L);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        float d = getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * d);

        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.bg_white));
        root.setPadding(pad, pad, pad, pad);

        TextView tvTitle = new TextView(requireContext());
        tvTitle.setText("Chọn phòng thứ 2 để so sánh");
        tvTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.primary_black));
        tvTitle.setTextSize(16f);
        tvTitle.setTypeface(null, Typeface.BOLD);
        root.addView(tvTitle);

        EditText etSearch = new EditText(requireContext());
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(44 * d));
        searchLp.topMargin = Math.round(10 * d);
        etSearch.setLayoutParams(searchLp);
        etSearch.setBackgroundResource(R.drawable.bg_input_field);
        etSearch.setHint("Tìm theo tên phòng hoặc quận...");
        etSearch.setTextSize(13f);
        etSearch.setPadding(Math.round(12 * d), 0, Math.round(12 * d), 0);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                currentQuery = s != null ? s.toString().trim().toLowerCase(Locale.ROOT) : "";
                renderList();
            }
        });
        root.addView(etSearch);

        progressBar = new ProgressBar(requireContext());
        LinearLayout.LayoutParams progLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        progLp.gravity = Gravity.CENTER_HORIZONTAL;
        progLp.topMargin = Math.round(16 * d);
        progressBar.setLayoutParams(progLp);
        root.addView(progressBar);

        tvEmpty = new TextView(requireContext());
        tvEmpty.setText("Không tìm thấy phòng phù hợp");
        tvEmpty.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
        tvEmpty.setGravity(Gravity.CENTER);
        tvEmpty.setPadding(0, Math.round(20 * d), 0, Math.round(20 * d));
        tvEmpty.setVisibility(View.GONE);
        root.addView(tvEmpty);

        ScrollView scroll = new ScrollView(requireContext());
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(360 * d));
        scrollLp.topMargin = Math.round(10 * d);
        scroll.setLayoutParams(scrollLp);

        listContainer = new LinearLayout(requireContext());
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listContainer);
        root.addView(scroll);

        loadCandidateRooms();
        return root;
    }

    private void loadCandidateRooms() {
        uniqueRooms.clear();
        savedFlags.clear();
        String token = TokenManager.getToken(requireContext());
        if (token != null && !token.isEmpty()) {
            RetrofitClient.getApiService().getSavedRooms(token, 1, 20)
                    .enqueue(new Callback<ApiResponse<List<RoomResponse>>>() {
                        @Override
                        public void onResponse(@NonNull Call<ApiResponse<List<RoomResponse>>> call,
                                               @NonNull Response<ApiResponse<List<RoomResponse>>> response) {
                            if (!isAdded()) return;
                            if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                                for (RoomResponse r : response.body().getData()) {
                                    if (r != null && r.getId() != excludeRoomId) {
                                        uniqueRooms.put(r.getId(), r);
                                        savedFlags.put(r.getId(), true);
                                    }
                                }
                            }
                            loadPublicRooms();
                        }

                        @Override
                        public void onFailure(@NonNull Call<ApiResponse<List<RoomResponse>>> call, @NonNull Throwable t) {
                            if (isAdded()) loadPublicRooms();
                        }
                    });
        } else {
            loadPublicRooms();
        }
    }

    private void loadPublicRooms() {
        Map<String, String> filters = new HashMap<>();
        filters.put("page", "1");
        filters.put("limit", "25");
        RetrofitClient.getApiService().getRooms(filters)
                .enqueue(new Callback<ApiResponse<RoomResponse.RoomsData>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<RoomResponse.RoomsData>> call,
                                           @NonNull Response<ApiResponse<RoomResponse.RoomsData>> response) {
                        if (!isAdded()) return;
                        if (progressBar != null) progressBar.setVisibility(View.GONE);
                        if (response.isSuccessful() && response.body() != null && response.body().getData() != null
                                && response.body().getData().getRooms() != null) {
                            for (RoomResponse r : response.body().getData().getRooms()) {
                                if (r != null && r.getId() != excludeRoomId && !uniqueRooms.containsKey(r.getId())) {
                                    uniqueRooms.put(r.getId(), r);
                                }
                            }
                        }
                        renderList();
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<RoomResponse.RoomsData>> call, @NonNull Throwable t) {
                        if (!isAdded()) return;
                        if (progressBar != null) progressBar.setVisibility(View.GONE);
                        renderList();
                    }
                });
    }

    private void renderList() {
        if (!isAdded() || listContainer == null) return;
        listContainer.removeAllViews();

        List<RoomResponse> filtered = new ArrayList<>();
        for (RoomResponse r : uniqueRooms.values()) {
            String title = r.getTitle() != null ? r.getTitle().toLowerCase(Locale.ROOT) : "";
            String district = r.getDistrict() != null ? r.getDistrict().toLowerCase(Locale.ROOT) : "";
            if (currentQuery.isEmpty() || title.contains(currentQuery) || district.contains(currentQuery)) {
                filtered.add(r);
            }
        }

        if (tvEmpty != null) tvEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);

        float d = getResources().getDisplayMetrics().density;
        int thumbSize = Math.round(56 * d);
        int pad = Math.round(10 * d);
        int gap = Math.round(8 * d);

        for (RoomResponse room : filtered) {
            LinearLayout row = new LinearLayout(requireContext());
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.bottomMargin = gap;
            row.setLayoutParams(rowLp);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.bg_input_field);
            row.setPadding(pad, pad, pad, pad);

            ImageView iv = new ImageView(requireContext());
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(thumbSize, thumbSize);
            ivLp.setMarginEnd(Math.round(10 * d));
            iv.setLayoutParams(ivLp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Glide.with(this).load(room.getThumbnailUrl()).placeholder(R.drawable.student_img_room_1).centerCrop().into(iv);

            LinearLayout info = new LinearLayout(requireContext());
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            info.setOrientation(LinearLayout.VERTICAL);

            TextView tvName = new TextView(requireContext());
            String prefix = Boolean.TRUE.equals(savedFlags.get(room.getId())) ? "★ " : "";
            tvName.setText(prefix + (room.getTitle() != null ? room.getTitle() : "Phòng trọ"));
            tvName.setTextColor(ContextCompat.getColor(requireContext(), R.color.primary_black));
            tvName.setTextSize(13f);
            tvName.setTypeface(null, Typeface.BOLD);
            tvName.setMaxLines(1);

            TextView tvMeta = new TextView(requireContext());
            tvMeta.setText(RoomCompareHelper.formatVnd(room.getPrice())
                    + " • " + String.format(Locale.US, "%.0f m²", room.getArea())
                    + (room.getDistrict() != null ? " • " + room.getDistrict() : ""));
            tvMeta.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
            tvMeta.setTextSize(11.5f);

            info.addView(tvName);
            info.addView(tvMeta);
            row.addView(iv);
            row.addView(info);

            row.setOnClickListener(v -> {
                if (listener != null) listener.onRoomSelected(room);
                dismiss();
            });
            listContainer.addView(row);
        }
    }
}
