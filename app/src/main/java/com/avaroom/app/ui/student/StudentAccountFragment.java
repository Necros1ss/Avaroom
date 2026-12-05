package com.avaroom.app.ui.student;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.avaroom.app.MainActivity;
import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentStudentAccountBinding;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;


import java.util.Map;

public class StudentAccountFragment extends Fragment {

    private FragmentStudentAccountBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentStudentAccountBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Click Phòng đã lưu
        if (binding.cardStatSaved != null) {
            binding.cardStatSaved.setOnClickListener(v -> {
                Navigation.findNavController(v).navigate(R.id.action_account_to_savedRooms);
            });
        }

        // Click Lịch xem phòng
        if (binding.cardStatAppointments != null) {
            binding.cardStatAppointments.setOnClickListener(v -> {
                Navigation.findNavController(v).navigate(R.id.action_account_to_appointments);
            });
        }

        // Click Đang thuê
        if (binding.cardStatRenting != null) {
            binding.cardStatRenting.setOnClickListener(v ->
                    new AlertDialog.Builder(requireContext())
                            .setTitle("Phòng đang thuê")
                            .setMessage("Bạn chưa có phòng đang thuê nào.")
                            .setPositiveButton("Tìm phòng", (d, w) ->
                                    Navigation.findNavController(v).navigate(R.id.studentHomeFragment))
                            .setNegativeButton("Đóng", null)
                            .show());
        }

        // Click eKYC Menu
        if (binding.menuEkyc != null) {
            binding.menuEkyc.setOnClickListener(v -> {
                Navigation.findNavController(v).navigate(R.id.action_account_to_ekyc);
            });
        }

        // Click Đổi mật khẩu
        if (binding.menuChangePassword != null) {
            binding.menuChangePassword.setOnClickListener(v -> {
                Navigation.findNavController(v).navigate(R.id.action_account_to_changePassword);
            });
        }

        // Click Ngôn ngữ ứng dụng
        if (binding.menuLanguage != null) {
            binding.menuLanguage.setOnClickListener(v -> {
                String[] languages = {"🇻🇳 Tiếng Việt (Vietnamese)", "🇬🇧 English (English)"};
                new AlertDialog.Builder(requireContext())
                        .setTitle("Chọn ngôn ngữ / Select Language")
                        .setItems(languages, (dialog, which) -> {
                            if (which == 0) {
                                if (binding.tvLanguageSubtitle != null) binding.tvLanguageSubtitle.setText("Tiếng Việt (Mặc định)");
                                if (binding.tvLanguageCode != null) binding.tvLanguageCode.setText("VIE");
                                Toast.makeText(requireContext(), "Đã chuyển sang Tiếng Việt", Toast.LENGTH_SHORT).show();
                            } else {
                                if (binding.tvLanguageSubtitle != null) binding.tvLanguageSubtitle.setText("English (Default)");
                                if (binding.tvLanguageCode != null) binding.tvLanguageCode.setText("ENG");
                                Toast.makeText(requireContext(), "Switched to English", Toast.LENGTH_SHORT).show();
                            }
                        })
                        .show();
            });
        }

        // Click Đăng xuất
        if (binding.menuLogout != null) {
            binding.menuLogout.setOnClickListener(v -> com.avaroom.app.utils.TokenManager.logout(requireActivity()));
        }

        // Notification bell ==> Notifications Fragment
        if (binding.btnNotificationAccount != null) {
            binding.btnNotificationAccount.setOnClickListener(v -> {
                Navigation.findNavController(v).navigate(R.id.action_account_to_notifications);
            });
        }

        // Profile icon ==> Student EKYC / Profile Fragment
        if (binding.btnProfileAccount != null) {
            binding.btnProfileAccount.setOnClickListener(v -> {
                Navigation.findNavController(v).navigate(R.id.action_account_to_ekyc);
            });
        }

    }

    @Override
    public void onResume() {
        super.onResume();
        loadUserProfile();
        loadAccountStats();
        if (binding != null) {
            com.avaroom.app.utils.NotificationUiHelper.refreshUnreadBadge(
                    requireContext(), binding.tvNotifBadgeAccount);
        }
    }

    private void loadAccountStats() {
        String token = com.avaroom.app.utils.TokenManager.getToken(requireContext());
        if (token == null) return;

        RetrofitClient.getApiService().getSavedRooms(token, 1, 50)
                .enqueue(new Callback<ApiResponse<java.util.List<com.avaroom.app.data.model.response.RoomResponse>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<java.util.List<com.avaroom.app.data.model.response.RoomResponse>>> call,
                                           @NonNull Response<ApiResponse<java.util.List<com.avaroom.app.data.model.response.RoomResponse>>> response) {
                        if (binding == null || !isAdded()) return;
                        if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                            int count = response.body().getData().size();
                            binding.tvStatSavedCount.setText(String.format(java.util.Locale.getDefault(), "%02d", count));
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<java.util.List<com.avaroom.app.data.model.response.RoomResponse>>> call, @NonNull Throwable t) {}
                });

        RetrofitClient.getApiService().getStudentAppointments(token, null, 1, 50)
                .enqueue(new Callback<com.avaroom.app.data.model.response.AppointmentResponse.AppointmentsListData>() {
                    @Override
                    public void onResponse(@NonNull Call<com.avaroom.app.data.model.response.AppointmentResponse.AppointmentsListData> call,
                                           @NonNull Response<com.avaroom.app.data.model.response.AppointmentResponse.AppointmentsListData> response) {
                        if (binding == null || !isAdded()) return;
                        if (response.isSuccessful() && response.body() != null) {
                            int count = response.body().getData() != null ? response.body().getData().size() : 0;
                            binding.tvStatAppointmentsCount.setText(String.format(java.util.Locale.getDefault(), "%02d", count));
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<com.avaroom.app.data.model.response.AppointmentResponse.AppointmentsListData> call, @NonNull Throwable t) {}
                });
    }

    private void loadUserProfile() {
        SharedPreferences pref = requireContext().getSharedPreferences("AvaroomAuth", Context.MODE_PRIVATE);
        String token = "Bearer " + pref.getString("ACCESS_TOKEN", "");
        RetrofitClient.getApiService().getMe(token).enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                   @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                if (!isAdded() || binding == null) return;
                if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                    Map<String, Object> data = response.body().getData();

                    // Lấy thông tin cơ bản
                    String fullName = stringValue(data.get("full_name"));
                    String email = stringValue(data.get("email"));

                    // Cập nhật lên View
                    if (binding.tvUserName != null && !fullName.isEmpty()) {
                        binding.tvUserName.setText(fullName);
                    }
                    if (binding.tvUserEmail != null && !email.isEmpty()) {
                        binding.tvUserEmail.setText(email);
                    }
                    // Lấy thông tin sinh viên từ data.get("studentProfile")
                    Object rawStudentProfile = data.get("studentProfile");
                    Map<?, ?> studentProfile = rawStudentProfile instanceof Map
                            ? (Map<?, ?>) rawStudentProfile : null;
                    String academicYear = studentProfile == null
                            ? "" : stringValue(studentProfile.get("academic_year"));
                    String studentCode = studentProfile == null
                            ? "" : stringValue(studentProfile.get("student_code"));
                    if (binding.tvUniversityInfo != null) {
                        String studentInfo = "";
                        if (!studentCode.isEmpty()) studentInfo = "MSSV: " + studentCode;
                        if (!academicYear.isEmpty()) {
                            studentInfo += (studentInfo.isEmpty() ? "" : " • ") + "Niên khóa: " + academicYear;
                        }
                        binding.tvUniversityInfo.setText(studentInfo.isEmpty()
                                ? "Thông tin học tập chưa cập nhật" : studentInfo);
                    }
                } else {
                    // Fallback: đọc từ SharedPreferences nếu API không trả dữ liệu
                    String fullName = pref.getString("USER_NAME", null);
                    String email = pref.getString("USER_EMAIL", null);
                    if (binding.tvUserName != null && fullName != null && !fullName.isEmpty()) {
                        binding.tvUserName.setText(fullName);
                    }
                    if (binding.tvUserEmail != null && email != null && !email.isEmpty()) {
                        binding.tvUserEmail.setText(email);
                    }
                }
            }
            @Override
            public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                if (!isAdded() || binding == null) return;
                // Fallback: đọc từ SharedPreferences khi lỗi mạng
                String fullName = pref.getString("USER_NAME", null);
                String email = pref.getString("USER_EMAIL", null);
                if (binding.tvUserName != null && fullName != null && !fullName.isEmpty()) {
                    binding.tvUserName.setText(fullName);
                }
                if (binding.tvUserEmail != null && email != null && !email.isEmpty()) {
                    binding.tvUserEmail.setText(email);
                }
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