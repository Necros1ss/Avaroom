package com.avaroom.app.ui.landlord;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.LandlordProfileResponse;
import com.avaroom.app.data.model.response.RoomResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.utils.TokenManager;
import com.bumptech.glide.Glide;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LandlordProfileFragment extends Fragment {

    private TextView tvName, tvPhone, tvEmail, tvVerifiedBadge;
    private TextView tvTotalRooms, tvOccupancy, tvRevenue, tvPendingBadge;
    private TextView tvFeaturedDistrict, tvFeaturedTitle, tvFeaturedMeta;
    private ImageView ivAvatar, ivFeaturedRoom;
    private View cardFeaturedRoom;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_landlord_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvName = view.findViewById(R.id.tv_landlord_name);
        tvPhone = view.findViewById(R.id.tv_landlord_phone);
        tvEmail = view.findViewById(R.id.tv_landlord_email);
        tvVerifiedBadge = view.findViewById(R.id.tv_landlord_verified_badge);
        ivAvatar = view.findViewById(R.id.iv_landlord_avatar);

        tvTotalRooms = view.findViewById(R.id.tv_profile_total_rooms);
        tvOccupancy = view.findViewById(R.id.tv_profile_occupancy);
        tvRevenue = view.findViewById(R.id.tv_profile_revenue);
        tvPendingBadge = view.findViewById(R.id.tv_profile_pending_badge);

        cardFeaturedRoom = view.findViewById(R.id.card_featured_room);
        tvFeaturedDistrict = view.findViewById(R.id.tv_featured_district);
        tvFeaturedTitle = view.findViewById(R.id.tv_featured_title);
        tvFeaturedMeta = view.findViewById(R.id.tv_featured_meta);
        ivFeaturedRoom = view.findViewById(R.id.iv_featured_room);

        bindNav(view, R.id.btn_edit_landlord_profile, R.id.action_profile_to_editProfile);
        bindNav(view, R.id.menu_stats, R.id.action_profile_to_stats);
        bindNav(view, R.id.menu_landlord_reviews, R.id.action_profile_to_reviews);
        bindNav(view, R.id.btn_profile_notifications, R.id.action_profile_to_notifications);
        bindNav(view, R.id.menu_profile_appointments, R.id.landlordAppointmentsFragment);
        bindNav(view, R.id.menu_profile_rooms, R.id.landlordDashboardFragment);

        View menuLogout = view.findViewById(R.id.menu_landlord_logout);
        if (menuLogout != null) {
            menuLogout.setOnClickListener(v -> TokenManager.confirmAndLogout(this));
        }

        View menuPrivacy = view.findViewById(R.id.menu_landlord_privacy);
        if (menuPrivacy != null) {
            menuPrivacy.setOnClickListener(v ->
                    TokenManager.openExternalUrl(this, com.avaroom.app.BuildConfig.PRIVACY_POLICY_URL));
        }
        View menuTerms = view.findViewById(R.id.menu_landlord_terms);
        if (menuTerms != null) {
            menuTerms.setOnClickListener(v ->
                    TokenManager.openExternalUrl(this, com.avaroom.app.BuildConfig.TERMS_URL));
        }
        View btnDelete = view.findViewById(R.id.btn_landlord_delete_account);
        if (btnDelete != null) {
            btnDelete.setOnClickListener(v -> TokenManager.confirmAndDeleteAccount(this));
        }
    }

    private void bindNav(View root, int viewId, int destId) {
        View v = root.findViewById(viewId);
        if (v != null) {
            v.setOnClickListener(clicked -> Navigation.findNavController(clicked).navigate(destId));
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        loadProfile();
        loadStats();
        loadRoomsSummary();
        if (getView() != null) {
            TextView badge = getView().findViewById(R.id.tv_notif_badge_profile);
            com.avaroom.app.utils.NotificationUiHelper.refreshUnreadBadge(requireContext(), badge);
        }
    }

    private void loadProfile() {
        String token = TokenManager.getToken(requireContext());
        if (token == null) return;

        RetrofitClient.getApiService().getLandlordProfile(token)
                .enqueue(new Callback<ApiResponse<LandlordProfileResponse>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<LandlordProfileResponse>> call,
                                           @NonNull Response<ApiResponse<LandlordProfileResponse>> response) {
                        if (!isAdded() || getView() == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            LandlordProfileResponse p = response.body().getData();
                            if (tvName != null && p.getFullName() != null) tvName.setText(p.getFullName());
                            if (tvPhone != null) tvPhone.setText(p.getPhoneNumber() != null ? p.getPhoneNumber() : "");
                            if (tvEmail != null) tvEmail.setText(p.getEmail() != null ? p.getEmail() : "");
                            if (tvVerifiedBadge != null) {
                                boolean active = "ACTIVE".equalsIgnoreCase(p.getStatus());
                                tvVerifiedBadge.setText(active ? "Chủ trọ đã xác minh chính chủ" : "Chưa xác minh eKYC");
                            }
                            if (ivAvatar != null && p.getAvatarUrl() != null && !p.getAvatarUrl().isEmpty()) {
                                ivAvatar.setPadding(0, 0, 0, 0);
                                ivAvatar.setColorFilter(null);
                                Glide.with(LandlordProfileFragment.this).load(p.getAvatarUrl()).circleCrop().into(ivAvatar);
                            }
                        } else {
                            applyCachedProfileFallback();
                            Toast.makeText(requireContext(), "Không thể tải hồ sơ (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<LandlordProfileResponse>> call, @NonNull Throwable t) {
                        if (!isAdded()) return;
                        applyCachedProfileFallback();
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void applyCachedProfileFallback() {
        String cachedName = TokenManager.getUserName(requireContext());
        String cachedEmail = TokenManager.getUserEmail(requireContext());
        if (tvName != null && cachedName != null && !cachedName.isEmpty()) tvName.setText(cachedName);
        if (tvEmail != null && cachedEmail != null && !cachedEmail.isEmpty()) tvEmail.setText(cachedEmail);
    }

    private void loadStats() {
        String token = TokenManager.getToken(requireContext());
        if (token == null) return;

        RetrofitClient.getApiService().getLandlordStats(token, null).enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                   @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                if (!isAdded()) return;
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                        && response.body().getData() != null) {
                    int pending = response.body().getData().get("pending_appointments") instanceof Number
                            ? ((Number) response.body().getData().get("pending_appointments")).intValue() : 0;
                    if (tvPendingBadge != null) {
                        tvPendingBadge.setVisibility(pending > 0 ? View.VISIBLE : View.GONE);
                        tvPendingBadge.setText(pending + " đang chờ");
                    }
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                android.util.Log.w("LandlordProfile", "loadStats failed: " + t.getMessage());
            }
        });
    }

    private void loadRoomsSummary() {
        String token = TokenManager.getToken(requireContext());
        if (token == null) return;

        RetrofitClient.getApiService().getMyRooms(token).enqueue(new Callback<ApiResponse<List<RoomResponse>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<RoomResponse>>> call,
                                   @NonNull Response<ApiResponse<List<RoomResponse>>> response) {
                if (!isAdded() || getView() == null) return;
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                        && response.body().getData() != null) {
                    List<RoomResponse> rooms = response.body().getData();
                    int total = rooms.size();
                    int rented = 0;
                    long revenue = 0;
                    for (RoomResponse r : rooms) {
                        if ("RENTED".equalsIgnoreCase(r.getStatus())) {
                            rented++;
                            revenue += r.getPrice();
                        }
                    }
                    double occupancy = total > 0 ? (rented * 100.0 / total) : 0;
                    if (tvTotalRooms != null) tvTotalRooms.setText(String.valueOf(total));
                    if (tvOccupancy != null) tvOccupancy.setText(String.format(Locale.US, "%.0f%%", occupancy));
                    if (tvRevenue != null) {
                        double millions = revenue / 1_000_000.0;
                        tvRevenue.setText(String.format(Locale.US, "%.1f tr", millions));
                    }

                    if (!rooms.isEmpty() && cardFeaturedRoom != null) {
                        RoomResponse top = rooms.get(0);
                        cardFeaturedRoom.setVisibility(View.VISIBLE);
                        if (tvFeaturedDistrict != null) tvFeaturedDistrict.setText(top.getDistrict() != null ? top.getDistrict() : "");
                        if (tvFeaturedTitle != null) tvFeaturedTitle.setText(top.getTitle());
                        if (tvFeaturedMeta != null) {
                            String price = NumberFormat.getNumberInstance(new Locale("vi", "VN")).format(top.getPrice());
                            tvFeaturedMeta.setText(price + " đ/tháng • " + com.avaroom.app.utils.RoomActionHelper.formatRoomStatus(top.getStatus()));
                        }
                        if (ivFeaturedRoom != null && top.getThumbnailUrl() != null) {
                            Glide.with(LandlordProfileFragment.this).load(top.getThumbnailUrl()).centerCrop().into(ivFeaturedRoom);
                        }
                    }
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<RoomResponse>>> call, @NonNull Throwable t) {
                android.util.Log.w("LandlordProfile", "loadRoomsSummary failed: " + t.getMessage());
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        tvName = null;
        tvPhone = null;
        tvEmail = null;
        tvVerifiedBadge = null;
        tvTotalRooms = null;
        tvOccupancy = null;
        tvRevenue = null;
        tvPendingBadge = null;
        tvFeaturedDistrict = null;
        tvFeaturedTitle = null;
        tvFeaturedMeta = null;
        ivAvatar = null;
        ivFeaturedRoom = null;
        cardFeaturedRoom = null;
    }
}
