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

import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentChangePasswordBinding;
import com.avaroom.app.utils.TokenManager;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChangePasswordFragment extends Fragment {

    private FragmentChangePasswordBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentChangePasswordBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Click Back
        binding.btnBackPass.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        // Click Update password
        binding.btnSavePassword.setOnClickListener(v -> changePassword());
    }

    private void changePassword() {
        String oldPass = binding.etOldPass.getText() != null ? binding.etOldPass.getText().toString().trim() : "";
        String newPass = binding.etNewPass.getText() != null ? binding.etNewPass.getText().toString().trim() : "";
        String confirmPass = binding.etConfirmNewPass.getText() != null ? binding.etConfirmNewPass.getText().toString().trim() : "";

        if (oldPass.isEmpty() || newPass.isEmpty() || confirmPass.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng nhập đầy đủ các trường thông tin", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!newPass.equals(confirmPass)) {
            Toast.makeText(requireContext(), "Mật khẩu xác nhận không trùng khớp", Toast.LENGTH_SHORT).show();
            return;
        }

        if (newPass.length() < 6) {
            Toast.makeText(requireContext(), "Mật khẩu mới tối thiểu 6 ký tự", Toast.LENGTH_SHORT).show();
            return;
        }

        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập lại", Toast.LENGTH_SHORT).show();
            return;
        }

        binding.btnSavePassword.setEnabled(false);

        Map<String, String> body = new HashMap<>();
        body.put("old_password", oldPass);
        body.put("new_password", newPass);

        RetrofitClient.getApiService().changePassword(token, body)
                .enqueue(new Callback<ApiResponse<Object>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Object>> call,
                                           @NonNull Response<ApiResponse<Object>> response) {
                        if (!isAdded() || binding == null) return;
                        binding.btnSavePassword.setEnabled(true);
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Toast.makeText(requireContext(), "Đổi mật khẩu thành công. Vui lòng đăng nhập lại!", Toast.LENGTH_LONG).show();
                            TokenManager.clearSession(requireContext());
                            TokenManager.redirectToLogin(requireContext());
                        } else {
                            String errorMsg = "Đổi mật khẩu thất bại";
                            if (response.code() == 401) {
                                errorMsg = "Mật khẩu cũ không chính xác";
                            } else if (response.body() != null && response.body().getMessage() != null) {
                                errorMsg = response.body().getMessage();
                            }
                            Toast.makeText(requireContext(), errorMsg, Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Object>> call, @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        binding.btnSavePassword.setEnabled(true);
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
