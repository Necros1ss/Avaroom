package com.avaroom.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.avaroom.app.R;
import com.avaroom.app.data.model.request.VerifyOtpRequest;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.AuthResponse;
import com.avaroom.app.data.model.response.VerifyOtpResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentOtpBinding;
import com.avaroom.app.ui.ekyc.EkycFragment;
import com.avaroom.app.ui.landlord.LandlordMainActivity;
import com.avaroom.app.ui.student.StudentMainActivity;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class OtpFragment extends Fragment {
    private FragmentOtpBinding binding;
    private String email = "";
    private String otpFlow = "FORGOT_PASSWORD"; // "REGISTER" hoặc "FORGOT_PASSWORD"
    private String role = "STUDENT";
    private CountDownTimer resendTimer;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentOtpBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (getArguments() != null) {
            email = getArguments().getString("EMAIL_KEY", "");
            otpFlow = getArguments().getString("OTP_FLOW", "FORGOT_PASSWORD");
            role = getArguments().getString("ROLE_KEY", "STUDENT");
        }

        // Tùy chỉnh tiêu đề theo luồng
        if ("REGISTER".equals(otpFlow)) {
            binding.tvTitleOtp.setText("Kích hoạt tài khoản");
            binding.tvSubOtp.setText("Mã xác thực 6 số đã được gửi tới " + email + ". Vui lòng nhập để hoàn tất đăng ký.");
        } else {
            binding.tvTitleOtp.setText("Xác thực OTP");
            binding.tvSubOtp.setText("Mã xác thực khôi phục mật khẩu đã được gửi tới " + email + ".");
        }

        binding.btnConfirmOtp.setOnClickListener(v -> {
            String otp = binding.etOtpCode.getText() != null ? binding.etOtpCode.getText().toString().trim() : "";
            if (otp.length() < 6) {
                Toast.makeText(requireContext(), "Vui lòng nhập đủ mã OTP 6 số", Toast.LENGTH_SHORT).show();
                return;
            }
            binding.btnConfirmOtp.setEnabled(false);
            VerifyOtpRequest request = new VerifyOtpRequest(email, otp);

            RetrofitClient.getApiService().verifyOtp(request).enqueue(new Callback<ApiResponse<VerifyOtpResponse>>() {
                @Override
                public void onResponse(@NonNull Call<ApiResponse<VerifyOtpResponse>> call, @NonNull Response<ApiResponse<VerifyOtpResponse>> response) {
                    if (!isAdded() || binding == null) return;
                    binding.btnConfirmOtp.setEnabled(true);
                    if (response.isSuccessful() && response.body() != null && response.body().isSuccess() && response.body().getData() != null) {
                        VerifyOtpResponse resData = response.body().getData();

                        if ("REGISTER".equals(otpFlow)) {
                            // LUỒNG 1: ĐĂNG KÝ
                            String userRole = resData.getUser() != null ? resData.getUser().getRole() : role;
                            if (resData.getTokens() != null && resData.getUser() != null) {
                                AuthResponse.UserData userData = resData.getUser();
                                com.avaroom.app.utils.TokenManager.saveSession(
                                        requireContext(),
                                        resData.getTokens().getAccessToken(),
                                        resData.getTokens().getRefreshToken(),
                                        userData.getRole(),
                                        userData.getFullName(),
                                        userData.getEmail(),
                                        userData.getId()
                                );
                                com.avaroom.app.utils.TokenManager.setRequiresEkyc(
                                        requireContext(),
                                        "LANDLORD".equalsIgnoreCase(userRole)
                                );
                                com.avaroom.app.utils.FcmTokenHelper.syncToken(requireContext());
                            }

                            Toast.makeText(requireContext(), "Xác thực tài khoản thành công!", Toast.LENGTH_SHORT).show();

                            // Điều hướng vào màn hình chính phù hợp theo Role
                            Intent intent;
                            if ("LANDLORD".equalsIgnoreCase(userRole)) {
                                Bundle bundle = new Bundle();
                                bundle.putString("USER_ROLE", userRole);
                                Navigation.findNavController(v).navigate(R.id.action_otpFragment_to_ekycFragment, bundle);
                            } else {
                                intent = new Intent(requireActivity(), StudentMainActivity.class);
                                startActivity(intent);
                                requireActivity().finish();
                            }

                        } else {
                            // LUỒNG 2: QUÊN MẬT KHẨU
                            // Chuyển sang màn hình Đặt lại mật khẩu với reset_token
                            String resetToken = resData.getResetToken();
                            Bundle bundle = new Bundle();
                            bundle.putString("RESET_TOKEN_KEY", resetToken);
                            Navigation.findNavController(v).navigate(R.id.action_otpFragment_to_resetPasswordFragment, bundle);
                        }
                    } else {
                        String errMsg = "Mã OTP không đúng hoặc đã hết hạn";
                        if (response.body() != null && response.body().getMessage() != null) {
                            errMsg = response.body().getMessage();
                        }
                        Toast.makeText(requireContext(), errMsg, Toast.LENGTH_SHORT).show();
                    }
                }

                @Override
                public void onFailure(@NonNull Call<ApiResponse<VerifyOtpResponse>> call, @NonNull Throwable t) {
                    if (!isAdded() || binding == null) return;
                    binding.btnConfirmOtp.setEnabled(true);
                    Toast.makeText(requireContext(), "Lỗi kết nối máy chủ: " + (t.getMessage() != null ? t.getMessage() : ""), Toast.LENGTH_SHORT).show();
                }
            });
        });

        binding.btnBackOtp.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        startResendCountdown();
        binding.btnResendOtp.setOnClickListener(v -> resendOtpCode());
    }

    private void startResendCountdown() {
        if (resendTimer != null) resendTimer.cancel();
        if (binding == null || !isAdded()) return;
        binding.btnResendOtp.setEnabled(false);
        resendTimer = new CountDownTimer(60_000L, 1_000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                if (!isAdded() || binding == null) return;
                long seconds = Math.max(1L, millisUntilFinished / 1000L);
                binding.btnResendOtp.setText("Gửi lại mã OTP (" + seconds + "s)");
                binding.btnResendOtp.setTextColor(getResources().getColor(R.color.text_secondary, null));
            }

            @Override
            public void onFinish() {
                if (!isAdded() || binding == null) return;
                binding.btnResendOtp.setEnabled(true);
                binding.btnResendOtp.setText("Gửi lại mã OTP");
                binding.btnResendOtp.setTextColor(getResources().getColor(R.color.primary_dark, null));
            }
        }.start();
    }

    private void resendOtpCode() {
        if (!isAdded() || binding == null || email.isEmpty()) return;
        binding.btnResendOtp.setEnabled(false);
        java.util.Map<String, String> body = new java.util.HashMap<>();
        body.put("email", email);
        body.put("purpose", otpFlow);

        RetrofitClient.getApiService().resendOtp(body).enqueue(new Callback<ApiResponse<Object>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Object>> call, @NonNull Response<ApiResponse<Object>> response) {
                if (!isAdded() || binding == null) return;
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    Toast.makeText(requireContext(), "Đã gửi lại mã OTP mới", Toast.LENGTH_SHORT).show();
                    startResendCountdown();
                } else {
                    binding.btnResendOtp.setEnabled(true);
                    Toast.makeText(requireContext(), "Không thể gửi lại mã OTP, vui lòng thử lại", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Object>> call, @NonNull Throwable t) {
                if (!isAdded() || binding == null) return;
                binding.btnResendOtp.setEnabled(true);
                Toast.makeText(requireContext(), "Lỗi kết nối khi gửi lại OTP", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (resendTimer != null) {
            resendTimer.cancel();
            resendTimer = null;
        }
        binding = null;
    }
}
