package com.avaroom.app.ui.landlord;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.LandlordProfileResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentEditProfileBinding;
import com.avaroom.app.utils.TokenManager;
import java.util.HashMap;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class EditProfileFragment extends Fragment {

    private FragmentEditProfileBinding binding;
    private String currentAvatarUrl = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentEditProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnBackEditProfile.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        binding.btnSaveLandlordProfile.setOnClickListener(v -> saveProfile(v));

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
                        if (!isAdded() || binding == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            LandlordProfileResponse p = response.body().getData();
                            currentAvatarUrl = p.getAvatarUrl() != null ? p.getAvatarUrl() : "";
                            if (p.getFullName() != null) {
                                binding.tvEditProfileName.setText(p.getFullName());
                                binding.etFullName.setText(p.getFullName());
                            }
                            binding.tvEditProfileCode.setText("Mã định danh chủ trọ: #AVR-" + p.getId());
                            if (p.getPhoneNumber() != null) {
                                binding.etPhoneNumber.setText(p.getPhoneNumber());
                            }
                            if (p.getContactAddress() != null) {
                                binding.etContactAddress.setText(p.getContactAddress());
                            }
                        } else {
                            Toast.makeText(requireContext(), "Không thể tải hồ sơ (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<LandlordProfileResponse>> call, @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void saveProfile(View navView) {
        String token = TokenManager.getToken(requireContext());
        if (token == null) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập lại", Toast.LENGTH_SHORT).show();
            return;
        }

        String fullName = binding.etFullName.getText().toString().trim();
        String phone = binding.etPhoneNumber.getText().toString().trim();
        String contactAddress = binding.etContactAddress.getText().toString().trim();

        if (fullName.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng nhập họ và tên", Toast.LENGTH_SHORT).show();
            return;
        }

        Map<String, Object> body = new HashMap<>();
        body.put("full_name", fullName);
        body.put("phone_number", phone);
        body.put("contact_address", contactAddress);
        body.put("avatar_url", currentAvatarUrl);

        RetrofitClient.getApiService().updateLandlordProfile(token, body)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded() || binding == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Toast.makeText(requireContext(), "Cập nhật hồ sơ chủ trọ thành công!", Toast.LENGTH_SHORT).show();
                            Navigation.findNavController(navView).navigateUp();
                        } else {
                            String msg = (response.body() != null && response.body().getMessage() != null)
                                    ? response.body().getMessage()
                                    : "Cập nhật thất bại (" + response.code() + ")";
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
