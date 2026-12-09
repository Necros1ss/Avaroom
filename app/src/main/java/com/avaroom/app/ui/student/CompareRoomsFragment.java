package com.avaroom.app.ui.student;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.RoomResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.utils.RoomCompareHelper;
import com.bumptech.glide.Glide;

import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CompareRoomsFragment extends Fragment {

    public static final String ARG_ROOM_ID_1 = "room_id_1";
    public static final String ARG_ROOM_ID_2 = "room_id_2";

    private long roomIdA = -1L;
    private long roomIdB = -1L;
    private RoomResponse roomA;
    private RoomResponse roomB;

    private View layoutStickyRooms;
    private LinearLayout layoutSections;
    private View progressCompare;
    private View layoutError;
    private TextView tvError;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_compare_rooms, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (getArguments() != null) {
            roomIdA = getArguments().getLong(ARG_ROOM_ID_1, -1L);
            roomIdB = getArguments().getLong(ARG_ROOM_ID_2, -1L);
        }

        layoutStickyRooms = view.findViewById(R.id.layout_sticky_rooms);
        layoutSections = view.findViewById(R.id.layout_compare_sections);
        progressCompare = view.findViewById(R.id.progress_compare);
        layoutError = view.findViewById(R.id.layout_compare_error);
        tvError = view.findViewById(R.id.tv_compare_error);

        View btnBack = view.findViewById(R.id.btn_back_compare);
        if (btnBack != null) btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        View btnRetry = view.findViewById(R.id.btn_compare_retry);
        if (btnRetry != null) btnRetry.setOnClickListener(v -> loadComparison());

        View btnChangeB = view.findViewById(R.id.btn_change_room_b);
        if (btnChangeB != null) {
            btnChangeB.setOnClickListener(v -> {
                if (roomIdA <= 0) return;
                SelectRoomCompareBottomSheet sheet = SelectRoomCompareBottomSheet.newInstance(roomIdA);
                sheet.setOnRoomSelectedListener(selected -> {
                    if (selected != null && selected.getId() != roomIdA) {
                        roomIdB = selected.getId();
                        loadComparison();
                    }
                });
                sheet.show(getParentFragmentManager(), "change_compare_room_b");
            });
        }

        loadComparison();
    }

    private void loadComparison() {
        if (roomIdA <= 0 || roomIdB <= 0 || roomIdA == roomIdB) {
            showError("Cần chọn 2 phòng trọ khác nhau để so sánh");
            return;
        }

        if (progressCompare != null) progressCompare.setVisibility(View.VISIBLE);
        if (layoutError != null) layoutError.setVisibility(View.GONE);
        if (layoutStickyRooms != null) layoutStickyRooms.setVisibility(View.GONE);

        Location loc = getLastKnownLocationIfPermitted();
        Double lat = loc != null ? loc.getLatitude() : null;
        Double lng = loc != null ? loc.getLongitude() : null;

        RetrofitClient.getApiService().compareRooms(roomIdA + "," + roomIdB, lat, lng)
                .enqueue(new Callback<ApiResponse<RoomResponse.RoomsData>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<RoomResponse.RoomsData>> call,
                                           @NonNull Response<ApiResponse<RoomResponse.RoomsData>> response) {
                        if (!isAdded() || getView() == null) return;
                        if (progressCompare != null) progressCompare.setVisibility(View.GONE);

                        if (response.isSuccessful()
                                && response.body() != null
                                && response.body().isSuccess()
                                && response.body().getData() != null
                                && response.body().getData().getRooms() != null
                                && response.body().getData().getRooms().size() >= 2) {
                            List<RoomResponse> rooms = response.body().getData().getRooms();
                            roomA = rooms.get(0);
                            roomB = rooms.get(1);
                            bindStickyHeader(getView());
                            renderComparisonSections();
                        } else {
                            String msg = (response.body() != null && response.body().getMessage() != null)
                                    ? response.body().getMessage()
                                    : "Không thể tải dữ liệu so sánh (" + response.code() + ")";
                            showError(msg);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<RoomResponse.RoomsData>> call, @NonNull Throwable t) {
                        if (!isAdded() || getView() == null) return;
                        if (progressCompare != null) progressCompare.setVisibility(View.GONE);
                        showError("Lỗi kết nối tới server");
                    }
                });
    }

    private void showError(String msg) {
        if (layoutStickyRooms != null) layoutStickyRooms.setVisibility(View.GONE);
        if (layoutSections != null) layoutSections.removeAllViews();
        if (tvError != null) tvError.setText(msg);
        if (layoutError != null) layoutError.setVisibility(View.VISIBLE);
    }

    private void bindStickyHeader(View root) {
        if (layoutStickyRooms == null || roomA == null || roomB == null) return;
        layoutStickyRooms.setVisibility(View.VISIBLE);

        bindOneHeader(
                root.findViewById(R.id.iv_compare_thumb_a),
                root.findViewById(R.id.tv_compare_status_a),
                root.findViewById(R.id.tv_compare_title_a),
                root.findViewById(R.id.btn_compare_detail_a),
                root.findViewById(R.id.btn_compare_book_a),
                roomA
        );
        bindOneHeader(
                root.findViewById(R.id.iv_compare_thumb_b),
                root.findViewById(R.id.tv_compare_status_b),
                root.findViewById(R.id.tv_compare_title_b),
                root.findViewById(R.id.btn_compare_detail_b),
                root.findViewById(R.id.btn_compare_book_b),
                roomB
        );
    }

    private void bindOneHeader(ImageView ivThumb, TextView tvStatus, TextView tvTitle,
                               TextView btnDetail, TextView btnBook, RoomResponse room) {
        if (ivThumb != null) {
            Glide.with(this)
                    .load(room.getThumbnailUrl())
                    .placeholder(R.drawable.student_img_room_1)
                    .centerCrop()
                    .into(ivThumb);
        }
        if (tvTitle != null) tvTitle.setText(room.getTitle() != null ? room.getTitle() : "Phòng trọ");

        boolean rented = RoomCompareHelper.isRented(room);
        if (tvStatus != null) tvStatus.setVisibility(rented ? View.VISIBLE : View.GONE);

        if (btnDetail != null) {
            btnDetail.setOnClickListener(v -> {
                Bundle args = new Bundle();
                args.putLong("room_id", room.getId());
                Navigation.findNavController(v).navigate(R.id.action_compare_to_roomDetail, args);
            });
        }
        if (btnBook != null) {
            if (rented) {
                btnBook.setEnabled(false);
                btnBook.setAlpha(0.45f);
                btnBook.setText("Đã thuê");
                btnBook.setOnClickListener(v ->
                        Toast.makeText(requireContext(), "Phòng này đã được cho thuê", Toast.LENGTH_SHORT).show());
            } else {
                btnBook.setEnabled(true);
                btnBook.setAlpha(1f);
                btnBook.setText("Đặt lịch");
                btnBook.setOnClickListener(v -> {
                    Bundle args = new Bundle();
                    args.putLong("room_id", room.getId());
                    Navigation.findNavController(v).navigate(R.id.action_compare_to_booking, args);
                });
            }
        }
    }

    private void renderComparisonSections() {
        if (!isAdded() || layoutSections == null || roomA == null || roomB == null) return;
        layoutSections.removeAllViews();

        // 1. GIÁ PHÒNG
        LinearLayout priceCard = addSectionCard("💰 GIÁ PHÒNG & CHI PHÍ");
        addComparisonRow(priceCard, "Giá thuê / tháng",
                RoomCompareHelper.formatVnd(roomA.getPrice()),
                RoomCompareHelper.formatVnd(roomB.getPrice()),
                RoomCompareHelper.compareLowerBetter(roomA.getPrice(), roomB.getPrice()));
        long fixedA = RoomCompareHelper.fixedMonthlyCost(roomA);
        long fixedB = RoomCompareHelper.fixedMonthlyCost(roomB);
        addComparisonRow(priceCard, "Chi phí cố định / tháng (gồm mạng & gửi xe)",
                RoomCompareHelper.formatVnd(fixedA),
                RoomCompareHelper.formatVnd(fixedB),
                RoomCompareHelper.compareLowerBetter(fixedA, fixedB));
        long sqmA = RoomCompareHelper.pricePerSqm(roomA);
        long sqmB = RoomCompareHelper.pricePerSqm(roomB);
        addComparisonRow(priceCard, "Đơn giá / m²",
                sqmA > 0 ? RoomCompareHelper.formatVnd(sqmA) + "/m²" : "—",
                sqmB > 0 ? RoomCompareHelper.formatVnd(sqmB) + "/m²" : "—",
                RoomCompareHelper.compareLowerBetter(sqmA, sqmB));
        addComparisonRow(priceCard, "Tiền cọc",
                RoomCompareHelper.formatOptionalFee(roomA.getDeposit(), "đ"),
                RoomCompareHelper.formatOptionalFee(roomB.getDeposit(), "đ"), 0);
        addComparisonRow(priceCard, "Tiền điện",
                RoomCompareHelper.formatOptionalFee(roomA.getElectricityCost(), "đ/kWh"),
                RoomCompareHelper.formatOptionalFee(roomB.getElectricityCost(), "đ/kWh"), 0);
        addComparisonRow(priceCard, "Tiền nước",
                RoomCompareHelper.formatOptionalFee(roomA.getWaterCost(), "đ/tháng"),
                RoomCompareHelper.formatOptionalFee(roomB.getWaterCost(), "đ/tháng"), 0);

        // 2. DIỆN TÍCH & KHÔNG GIAN
        LinearLayout areaCard = addSectionCard("📐 DIỆN TÍCH & KHÔNG GIAN");
        addComparisonRow(areaCard, "Diện tích",
                String.format(Locale.US, "%.1f m²", roomA.getArea()),
                String.format(Locale.US, "%.1f m²", roomB.getArea()),
                RoomCompareHelper.compareHigherBetter(roomA.getArea(), roomB.getArea()));
        addComparisonRow(areaCard, "Loại phòng",
                RoomCompareHelper.formatRoomType(roomA.getRoomType()),
                RoomCompareHelper.formatRoomType(roomB.getRoomType()), 0);
        addComparisonRow(areaCard, "Số người ở tối đa",
                roomA.getMaxOccupants() > 0 ? roomA.getMaxOccupants() + " người" : "Chưa cập nhật",
                roomB.getMaxOccupants() > 0 ? roomB.getMaxOccupants() + " người" : "Chưa cập nhật", 0);

        // 3. VỊ TRÍ
        LinearLayout locCard = addSectionCard("📍 VỊ TRÍ");
        addComparisonRow(locCard, "Quận / Khu vực",
                nonEmptyOrDash(roomA.getDistrict()),
                nonEmptyOrDash(roomB.getDistrict()), 0);
        addComparisonRow(locCard, "Địa chỉ",
                nonEmptyOrDash(roomA.getAddress()),
                nonEmptyOrDash(roomB.getAddress()), 0);
        if (roomA.getDistanceKm() != null || roomB.getDistanceKm() != null) {
            double distA = roomA.getDistanceKm() != null ? roomA.getDistanceKm() : -1;
            double distB = roomB.getDistanceKm() != null ? roomB.getDistanceKm() : -1;
            addComparisonRow(locCard, "Cách vị trí hiện tại",
                    distA >= 0 ? String.format(Locale.US, "%.1f km", distA) : "—",
                    distB >= 0 ? String.format(Locale.US, "%.1f km", distB) : "—",
                    RoomCompareHelper.compareLowerBetter(distA, distB));
        }

        // 4. TIỆN ÍCH (động theo DB + nhóm cốt lõi)
        LinearLayout amenityCard = addSectionCard("✨ TIỆN ÍCH");
        List<String> amenityLabels = RoomCompareHelper.mergedAmenityLabels(roomA, roomB);
        int scoreA = RoomCompareHelper.amenityScore(roomA, amenityLabels);
        int scoreB = RoomCompareHelper.amenityScore(roomB, amenityLabels);
        addComparisonRow(amenityCard, "Tổng số tiện ích",
                scoreA + " / " + amenityLabels.size(),
                scoreB + " / " + amenityLabels.size(),
                RoomCompareHelper.compareHigherBetter(scoreA, scoreB));
        for (String label : amenityLabels) {
            boolean hasA = RoomCompareHelper.hasAmenity(roomA, label);
            boolean hasB = RoomCompareHelper.hasAmenity(roomB, label);
            int winner = (hasA == hasB) ? 0 : (hasA ? -1 : 1);
            addComparisonRow(amenityCard, label,
                    hasA ? "✓ Có" : "✕ Không",
                    hasB ? "✓ Có" : "✕ Không", winner);
        }

        // 5. ĐÁNH GIÁ & RATE SAO CHỦ TRỌ
        LinearLayout ratingCard = addSectionCard("⭐ ĐÁNH GIÁ & CHỦ TRỌ");
        addComparisonRow(ratingCard, "Đánh giá phòng",
                roomA.getFormattedRating(),
                roomB.getFormattedRating(),
                RoomCompareHelper.compareRatings(
                        roomA.getAverageRating(), roomA.getReviewCount(),
                        roomB.getAverageRating(), roomB.getReviewCount()));

        RoomResponse.LandlordInfo lA = roomA.getLandlord();
        RoomResponse.LandlordInfo lB = roomB.getLandlord();
        String nameA = lA != null && lA.getFullName() != null ? lA.getFullName() + (lA.isVerified() ? " ✓" : "") : "Chủ trọ";
        String nameB = lB != null && lB.getFullName() != null ? lB.getFullName() + (lB.isVerified() ? " ✓" : "") : "Chủ trọ";
        addComparisonRow(ratingCard, "Chủ trọ", nameA, nameB, 0);

        addComparisonRow(ratingCard, "Rate sao chủ trọ",
                lA != null ? lA.getFormattedRating() : "Chưa có đánh giá",
                lB != null ? lB.getFormattedRating() : "Chưa có đánh giá",
                RoomCompareHelper.compareRatings(
                        lA != null ? lA.getAverageRating() : null, lA != null ? lA.getReviewCount() : 0,
                        lB != null ? lB.getAverageRating() : null, lB != null ? lB.getReviewCount() : 0));
    }

    private LinearLayout addSectionCard(String title) {
        float d = getResources().getDisplayMetrics().density;
        CardView card = new CardView(requireContext());
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(0, 0, 0, Math.round(12 * d));
        card.setLayoutParams(cardLp);
        card.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.bg_white));
        card.setRadius(14 * d);
        card.setCardElevation(1.5f * d);

        LinearLayout inner = new LinearLayout(requireContext());
        inner.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(12 * d);
        inner.setPadding(pad, pad, pad, pad);

        TextView tvHeader = new TextView(requireContext());
        tvHeader.setText(title);
        tvHeader.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_muted));
        tvHeader.setTextSize(11f);
        tvHeader.setTypeface(null, Typeface.BOLD);
        inner.addView(tvHeader);

        card.addView(inner);
        layoutSections.addView(card);
        return inner;
    }

    /**
     * Mỗi tiêu chí là 1 hàng ngang (Row-based) gồm tiêu đề + 2 ô 50%–50%,
     * đảm bảo 2 cột luôn thẳng hàng kể cả khi nội dung xuống nhiều dòng.
     */
    private void addComparisonRow(LinearLayout parent, String label, String valA, String valB, int winner) {
        float d = getResources().getDisplayMetrics().density;

        View divider = new View(requireContext());
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(d)));
        divLp.setMargins(0, Math.round(8 * d), 0, Math.round(6 * d));
        divider.setLayoutParams(divLp);
        divider.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.border_subtle));
        parent.addView(divider);

        TextView tvLabel = new TextView(requireContext());
        tvLabel.setText(label);
        tvLabel.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
        tvLabel.setTextSize(11f);
        parent.addView(tvLabel);

        LinearLayout row = new LinearLayout(requireContext());
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = Math.round(4 * d);
        row.setLayoutParams(rowLp);
        row.setOrientation(LinearLayout.HORIZONTAL);

        row.addView(createCell(valA, winner < 0, true));
        row.addView(createCell(valB, winner > 0, false));
        parent.addView(row);
    }

    private TextView createCell(String text, boolean highlight, boolean isLeft) {
        float d = getResources().getDisplayMetrics().density;
        TextView tv = new TextView(requireContext());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        if (isLeft) lp.setMarginEnd(Math.round(4 * d));
        else lp.setMarginStart(Math.round(4 * d));
        tv.setLayoutParams(lp);
        int padH = Math.round(8 * d);
        int padV = Math.round(6 * d);
        tv.setPadding(padH, padV, padH, padV);
        tv.setGravity(Gravity.CENTER_VERTICAL);
        tv.setText(text);
        tv.setTextSize(12.5f);

        if (highlight) {
            tv.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.accent_green_light));
            tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_green_dark));
            tv.setTypeface(null, Typeface.BOLD);
        } else {
            tv.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.bg_gray_light));
            tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
        }
        return tv;
    }

    @SuppressLint("MissingPermission")
    @Nullable
    private Location getLastKnownLocationIfPermitted() {
        Context ctx = getContext();
        if (ctx == null) return null;
        boolean granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        if (!granted) return null;
        LocationManager lm = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) return null;
        Location best = null;
        for (String provider : lm.getProviders(true)) {
            Location loc = lm.getLastKnownLocation(provider);
            if (loc != null && (best == null || loc.getAccuracy() < best.getAccuracy())) {
                best = loc;
            }
        }
        return best;
    }

    private static String nonEmptyOrDash(@Nullable String val) {
        return (val != null && !val.trim().isEmpty()) ? val.trim() : "Chưa cập nhật";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        layoutStickyRooms = null;
        layoutSections = null;
        progressCompare = null;
        layoutError = null;
        tvError = null;
    }
}
