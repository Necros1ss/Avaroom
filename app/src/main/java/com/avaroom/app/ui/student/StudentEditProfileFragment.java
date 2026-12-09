package com.avaroom.app.ui.student;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentStudentEditProfileBinding;
import com.avaroom.app.utils.TokenManager;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class StudentEditProfileFragment extends Fragment {

    private FragmentStudentEditProfileBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentStudentEditProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        View btnBack = view.findViewById(R.id.btn_back_edit_profile);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        }

        binding.btnSaveProfile.setOnClickListener(v -> saveProfile());

        loadProfile();
    }

    private void loadProfile() {
        String token = TokenManager.getToken(requireContext());
        if (token == null) return;

        binding.progressProfile.setVisibility(View.VISIBLE);

        RetrofitClient.getApiService().getMe(token)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded() || binding == null) return;
                        binding.progressProfile.setVisibility(View.GONE);
                        if (response.isSuccessful() && response.body() != null
                                && response.body().getData() != null) {
                            Map<String, Object> data = response.body().getData();
                            String fullName = stringValue(data.get("full_name"));
                            String email = stringValue(data.get("email"));
                            String phone = stringValue(data.get("phone_number"));

                            binding.etFullName.setText(fullName);
                            binding.etEmail.setText(email);
                            binding.etPhone.setText(phone);
                            binding.tvHeaderStudentName.setText(!fullName.isEmpty() ? fullName : "Sinh viên");
                            binding.tvHeaderStudentEmail.setText(email);
                            binding.tvLockedStudentEmail.setText(!email.isEmpty() ? email : "Chưa cập nhật");
                            if (!fullName.isEmpty()) {
                                String[] parts = fullName.split("\\s+");
                                String initial = parts.length >= 2
                                        ? ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase()
                                        : fullName.substring(0, Math.min(2, fullName.length())).toUpperCase();
                                binding.tvStudentAvatarInitial.setText(initial);
                            }

                            String avatarUrl = RetrofitClient.resolveMediaUrl(stringValue(data.get("avatar_url")));
                            if (avatarUrl != null && !avatarUrl.isEmpty()) {
                                binding.ivStudentAvatar.setVisibility(View.VISIBLE);
                                binding.tvStudentAvatarInitial.setVisibility(View.GONE);
                                com.bumptech.glide.Glide.with(StudentEditProfileFragment.this)
                                        .load(avatarUrl).circleCrop().into(binding.ivStudentAvatar);
                            }

                            Object rawProfile = data.get("studentProfile");
                            if (rawProfile instanceof Map) {
                                Map<?, ?> sp = (Map<?, ?>) rawProfile;
                                String code = stringValue(sp.get("student_code"));
                                String year = stringValue(sp.get("academic_year"));
                                boolean verified = Boolean.TRUE.equals(sp.get("is_edu_verified"));
                                binding.tvLockedStudentCode.setText(!code.isEmpty() ? code : "Chưa cập nhật");
                                binding.tvLockedAcademicYear.setText(!year.isEmpty() ? year : "Chưa cập nhật");
                                binding.tvVerifyStatusBadge.setText(verified ? "✓ Đã xác minh thẻ SV" : "Chưa xác minh thẻ SV");
                            }
                        } else {
                            Toast.makeText(requireContext(), "Không thể tải hồ sơ (" + response.code() + ")",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                          @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        binding.progressProfile.setVisibility(View.GONE);
                        Toast.makeText(requireContext(), "Không thể tải hồ sơ: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void saveProfile() {
        String fullName = binding.etFullName.getText() != null ? binding.etFullName.getText().toString().trim() : "";
        String phone = binding.etPhone.getText() != null ? binding.etPhone.getText().toString().trim() : "";

        if (fullName.isEmpty()) {
            binding.etFullName.setError("Vui lòng nhập họ và tên");
            binding.etFullName.requestFocus();
            return;
        }

        String token = TokenManager.getToken(requireContext());
        if (token == null) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập lại", Toast.LENGTH_SHORT).show();
            return;
        }

        binding.btnSaveProfile.setEnabled(false);
        binding.progressProfile.setVisibility(View.VISIBLE);

        Map<String, Object> body = new HashMap<>();
        body.put("full_name", fullName);
        body.put("phone_number", phone);

        RetrofitClient.getApiService().updateStudentProfile(token, body)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded() || binding == null) return;
                        binding.btnSaveProfile.setEnabled(true);
                        binding.progressProfile.setVisibility(View.GONE);
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            TokenManager.updateUserProfile(requireContext(), fullName, null);
                            Toast.makeText(requireContext(), "Cập nhật hồ sơ thành công!", Toast.LENGTH_SHORT).show();
                            Navigation.findNavController(binding.getRoot()).navigateUp();
                        } else {
                            String msg = (response.body() != null && response.body().getMessage() != null)
                                    ? response.body().getMessage()
                                    : "Cập nhật thất bại (" + response.code() + ")";
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                          @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        binding.btnSaveProfile.setEnabled(true);
                        binding.progressProfile.setVisibility(View.GONE);
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private String stringValue(Object value) {
        return value instanceof String ? ((String) value).trim() : "";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}