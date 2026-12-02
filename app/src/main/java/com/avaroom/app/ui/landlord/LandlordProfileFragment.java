package com.avaroom.app.ui.landlord;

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
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.LandlordProfileResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.utils.TokenManager;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LandlordProfileFragment extends Fragment {

    private TextView tvLandlordName, tvLandlordSubtitle;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_landlord_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvLandlordName = view.findViewById(R.id.tv_landlord_name);
        tvLandlordSubtitle = view.findViewById(R.id.tv_landlord_subtitle);

        View btnEdit = view.findViewById(R.id.btn_edit_landlord_profile);
        if (btnEdit != null) {
            btnEdit.setOnClickListener(v -> Navigation.findNavController(v).navigate(R.id.action_profile_to_editProfile));
        }

        View menuStats = view.findViewById(R.id.menu_stats);
        if (menuStats != null) {
            menuStats.setOnClickListener(v -> Navigation.findNavController(v).navigate(R.id.action_profile_to_stats));
        }

        View menuReviews = view.findViewById(R.id.menu_landlord_reviews);
        if (menuReviews != null) {
            menuReviews.setOnClickListener(v -> Navigation.findNavController(v).navigate(R.id.action_profile_to_reviews));
        }

        View menuLogout = view.findViewById(R.id.menu_landlord_logout);
        if (menuLogout != null) {
            menuLogout.setOnClickListener(v -> TokenManager.logout(requireActivity()));
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        loadProfile();
    }

    private void loadProfile() {
        String token = TokenManager.getToken(requireContext());
        if (token == null) return;

        RetrofitClient.getApiService().getLandlordProfile(token)
                .enqueue(new Callback<ApiResponse<LandlordProfileResponse>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<LandlordProfileResponse>> call,
                                           @NonNull Response<ApiResponse<LandlordProfileResponse>> response) {
                        if (!isAdded()) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            LandlordProfileResponse profile = response.body().getData();
                            if (tvLandlordName != null && profile.getFullName() != null) {
                                tvLandlordName.setText(profile.getFullName() + " • Chủ trọ");
                            }
                            if (tvLandlordSubtitle != null) {
                                String phone = profile.getPhoneNumber() != null ? profile.getPhoneNumber() : profile.getEmail();
                                String statusLabel = "ACTIVE".equalsIgnoreCase(profile.getStatus()) ? "Đã xác thực" : "Chưa xác thực";
                                tvLandlordSubtitle.setText(statusLabel + (phone != null ? " • " + phone : ""));
                            }
                        } else {
                            Toast.makeText(requireContext(), "Không thể tải hồ sơ (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<LandlordProfileResponse>> call, @NonNull Throwable t) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }
}
