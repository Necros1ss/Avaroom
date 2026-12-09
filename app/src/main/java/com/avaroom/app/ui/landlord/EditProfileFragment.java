package com.avaroom.app.ui.landlord;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.LandlordProfileResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentEditProfileBinding;
import com.avaroom.app.ui.ekyc.EkycFragment;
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
        binding.btnSaveLandlordProfile.setOnClickListener(this::saveProfile);
        binding.btnUpdateCccd.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putBoolean(EkycFragment.ARG_UPDATE_MODE, true);
            Navigation.findNavController(v).navigate(R.id.action_editProfile_to_ekyc, args);
        });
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
                        if (!isAdded() || binding == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            bindProfile(response.body().getData());
                        } else {
                            applyCachedProfileFallback();
                            Toast.makeText(requireContext(), "Không thể tải hồ sơ (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<LandlordProfileResponse>> call, @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        applyCachedProfileFallback();
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void applyCachedProfileFallback() {
        String cachedName = nonNull(TokenManager.getUserName(requireContext()));
        String cachedEmail = nonNull(TokenManager.getUserEmail(requireContext()));
        if (!cachedName.isEmpty()) {
            binding.tvEditProfileName.setText(cachedName);
            if (binding.etFullName.getText().toString().trim().isEmpty()) {
                binding.etFullName.setText(cachedName);
            }
        }
        if (!cachedEmail.isEmpty()) {
            binding.etEmail.setText(cachedEmail);
        }
    }

    private void bindProfile(LandlordProfileResponse p) {
        currentAvatarUrl = nonNull(p.getAvatarUrl());

        binding.tvEditProfileName.setText(nonNull(p.getFullName()));
        binding.tvEditProfileCode.setText("Mã định danh chủ trọ: #AVR-" + p.getId());

        binding.etFullName.setText(nonNull(p.getFullName()));
        binding.etPhoneNumber.setText(nonNull(p.getPhoneNumber()));
        binding.etContactAddress.setText(nonNull(p.getContactAddress()));
        binding.etEmail.setText(nonNull(p.getEmail()));

        boolean verified = p.hasCccdInfo();
        binding.tvEditProfileVerified.setText(verified
                ? "✓ Chủ trọ đã xác thực CCCD"
                : "Chưa xác thực CCCD");
        binding.tvEditProfileVerified.setTextColor(ContextCompat.getColor(
                requireContext(), verified ? R.color.accent_green : R.color.text_muted));

        if (verified) {
            binding.tvCccdEmpty.setVisibility(View.GONE);
            binding.layoutCccdDetails.setVisibility(View.VISIBLE);
            binding.tvCccdNumber.setText(orFallback(p.getIdentityCardNumber()));
            binding.tvCccdFullName.setText(orFallback(p.getCccdFullName()));
            binding.tvCccdDob.setText(orFallback(p.getDateOfBirth()));
            binding.tvCccdGender.setText(orFallback(p.getGender()));
            binding.tvCccdOrigin.setText(orFallback(p.getPlaceOfOrigin()));
            binding.tvCccdResidence.setText(orFallback(p.getPlaceOfResidence()));
            binding.tvCccdIssueDate.setText(orFallback(p.getIssueDate()));
            binding.tvCccdIssuePlace.setText(orFallback(p.getIssuePlace()));
            binding.btnUpdateCccd.setText("Chụp lại 2 mặt CCCD để cập nhật");
        } else {
            binding.tvCccdEmpty.setVisibility(View.VISIBLE);
            binding.layoutCccdDetails.setVisibility(View.GONE);
            binding.btnUpdateCccd.setText("Chụp 2 mặt CCCD để xác thực");
        }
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

        binding.btnSaveLandlordProfile.setEnabled(false);

        Map<String, Object> body = new HashMap<>();
        body.put("full_name", fullName);
        if (!phone.isEmpty()) {
            body.put("phone_number", phone);
        }
        body.put("contact_address", contactAddress);
        if (!currentAvatarUrl.isEmpty()) {
            body.put("avatar_url", currentAvatarUrl);
        }

        RetrofitClient.getApiService().updateLandlordProfile(token, body)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded() || binding == null) return;
                        binding.btnSaveLandlordProfile.setEnabled(true);
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            TokenManager.updateUserProfile(requireContext(), fullName, null);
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
                        binding.btnSaveLandlordProfile.setEnabled(true);
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private static String nonNull(@Nullable String val) {
        return val != null ? val.trim() : "";
    }

    private static String orFallback(@Nullable String val) {
        return (val != null && !val.trim().isEmpty()) ? val.trim() : "Chưa cập nhật";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
