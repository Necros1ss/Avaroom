package com.avaroom.app.ui.student;

import android.app.AlertDialog;
import android.content.Intent;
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
import com.avaroom.app.data.model.response.AppointmentResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentStudentAccountBinding;
import com.avaroom.app.utils.TokenManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class StudentAccountFragment extends Fragment {

    private FragmentStudentAccountBinding binding;
    private final List<AppointmentResponse.AppointmentRoom> rentedRooms = new ArrayList<>();
    private RoommatePostViewModel roommateViewModel;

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
            binding.cardStatRenting.setOnClickListener(v -> {
                if (rentedRooms.isEmpty()) {
                    new AlertDialog.Builder(requireContext())
                            .setTitle("Phòng đang thuê")
                            .setMessage("Bạn chưa có phòng đang thuê nào.")
                            .setPositiveButton("Tìm phòng", (d, w) ->
                                    Navigation.findNavController(v).navigate(R.id.studentHomeFragment))
                            .setNegativeButton("Đóng", null)
                            .show();
                    return;
                }
                if (roommateViewModel == null) {
                    roommateViewModel = new androidx.lifecycle.ViewModelProvider(requireActivity())
                            .get(RoommatePostViewModel.class);
                }
                AppointmentResponse.AppointmentRoom firstRoom = rentedRooms.get(0);
                String token = TokenManager.getToken(requireContext());
                if (token == null || token.isEmpty()) {
                    showMyRentedSheet(v, firstRoom, roommateViewModel.getCachedActivePost(firstRoom.getId()));
                    return;
                }
                roommateViewModel.fetchRoommatePostByRoom(token, firstRoom.getId(),
                        new RoommatePostViewModel.ActionCallback() {
                            @Override
                            public void onSuccess(@Nullable com.avaroom.app.data.model.response.RoommatePost post) {
                                if (!isAdded() || getView() == null) return;
                                showMyRentedSheet(v, firstRoom, post);
                            }

                            @Override
                            public void onError(@NonNull String message) {
                                if (!isAdded() || getView() == null) return;
                                showMyRentedSheet(v, firstRoom, roommateViewModel.getCachedActivePost(firstRoom.getId()));
                            }
                        });
            });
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

        // Ẩn mục Ngôn ngữ (bản phát hành chỉ hỗ trợ Tiếng Việt)
        if (binding.menuLanguage != null) {
            binding.menuLanguage.setVisibility(View.GONE);
        }

        // Click Chỉnh sửa hồ sơ cá nhân
        if (binding.menuAutoFilter != null) {
            binding.menuAutoFilter.setOnClickListener(v ->
                    Navigation.findNavController(v).navigate(R.id.action_account_to_editProfile));
        }

        // Click Đăng xuất
        if (binding.menuLogout != null) {
            binding.menuLogout.setOnClickListener(v -> TokenManager.confirmAndLogout(this));
        }

        if (binding.btnDeleteAccount != null) {
            binding.btnDeleteAccount.setOnClickListener(v ->
                    TokenManager.confirmAndDeleteAccount(this));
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
        loadAutoFilterSummary();
        if (binding != null) {
            com.avaroom.app.utils.NotificationUiHelper.refreshUnreadBadge(
                    requireContext(), binding.tvNotifBadgeAccount);
        }
    }

    private void loadAccountStats() {
        String token = com.avaroom.app.utils.TokenManager.getToken(requireContext());
        if (token == null) return;

        RetrofitClient.getApiService().getSavedRooms(token, 1, 1)
                .enqueue(new Callback<ApiResponse<java.util.List<com.avaroom.app.data.model.response.RoomResponse>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<java.util.List<com.avaroom.app.data.model.response.RoomResponse>>> call,
                                           @NonNull Response<ApiResponse<java.util.List<com.avaroom.app.data.model.response.RoomResponse>>> response) {
                        if (binding == null || !isAdded()) return;
                        if (response.isSuccessful() && response.body() != null) {
                            Integer total = response.body().getTotal();
                            int count = total != null
                                    ? total
                                    : (response.body().getData() != null ? response.body().getData().size() : 0);
                            binding.tvStatSavedCount.setText(String.format(java.util.Locale.getDefault(), "%02d", count));
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<java.util.List<com.avaroom.app.data.model.response.RoomResponse>>> call, @NonNull Throwable t) {
                        android.util.Log.w("StudentAccountFragment", "loadSavedCount failed", t);
                        if (binding != null && isAdded() && binding.tvStatSavedCount.getText().length() == 0) {
                            binding.tvStatSavedCount.setText("--");
                        }
                    }
                });

        RetrofitClient.getApiService().getStudentAppointments(token, null, 1, 1)
                .enqueue(new Callback<AppointmentResponse.AppointmentsListData>() {
                    @Override
                    public void onResponse(@NonNull Call<AppointmentResponse.AppointmentsListData> call,
                                           @NonNull Response<AppointmentResponse.AppointmentsListData> response) {
                        if (binding == null || !isAdded()) return;
                        if (response.isSuccessful() && response.body() != null) {
                            List<AppointmentResponse> list = response.body().getData();
                            int listSize = list != null ? list.size() : 0;
                            int count = Math.max(response.body().getTotal(), listSize);
                            binding.tvStatAppointmentsCount.setText(String.format(Locale.getDefault(), "%02d", count));
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<AppointmentResponse.AppointmentsListData> call, @NonNull Throwable t) {
                        android.util.Log.w("StudentAccountFragment", "loadAppointmentsCount failed", t);
                        if (binding != null && isAdded() && binding.tvStatAppointmentsCount.getText().length() == 0) {
                            binding.tvStatAppointmentsCount.setText("--");
                        }
                    }
                });

        RetrofitClient.getApiService().getStudentRentedRooms(token)
                .enqueue(new Callback<ApiResponse<List<AppointmentResponse.AppointmentRoom>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<List<AppointmentResponse.AppointmentRoom>>> call,
                                           @NonNull Response<ApiResponse<List<AppointmentResponse.AppointmentRoom>>> response) {
                        if (binding == null || !isAdded()) return;
                        if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                            rentedRooms.clear();
                            rentedRooms.addAll(response.body().getData());
                            if (binding.tvStatRentingCount != null) {
                                Integer total = response.body().getTotal();
                                int count = total != null ? total : rentedRooms.size();
                                binding.tvStatRentingCount.setText(String.format(Locale.getDefault(), "%02d", count));
                            }
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<List<AppointmentResponse.AppointmentRoom>>> call, @NonNull Throwable t) {
                        android.util.Log.w("StudentAccountFragment", "loadRentedRooms failed", t);
                        if (binding != null && isAdded() && binding.tvStatRentingCount != null
                                && binding.tvStatRentingCount.getText().length() == 0) {
                            binding.tvStatRentingCount.setText("--");
                        }
                    }
                });
    }

    private void loadUserProfile() {
        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) return;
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
                                ? "Chưa xác thực thẻ sinh viên" : studentInfo);
                    }
                } else {
                    applyCachedProfileFallback();
                }
            }
            @Override
            public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                if (!isAdded() || binding == null) return;
                applyCachedProfileFallback();
            }
        });
    }

    private void loadAutoFilterSummary() {
        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) return;
        RetrofitClient.getApiService().getStudentPreferences(token)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded() || binding == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                            Map<String, Object> pref = response.body().getData();
                            java.util.List<String> parts = new java.util.ArrayList<>();
                            if (pref.get("max_distance_km") instanceof Number) {
                                double dist = ((Number) pref.get("max_distance_km")).doubleValue();
                                if (dist > 0) {
                                    parts.add("Bán kính ≤ " + (dist == (long) dist ? String.valueOf((long) dist) : String.valueOf(dist)) + "km");
                                }
                            }
                            if (pref.get("budget_max") instanceof Number) {
                                long maxB = ((Number) pref.get("budget_max")).longValue();
                                if (maxB > 0) {
                                    parts.add("Dưới " + java.text.NumberFormat.getNumberInstance(new Locale("vi", "VN")).format(maxB) + "đ");
                                }
                            }
                            if (pref.get("preferred_room_types") instanceof java.util.List) {
                                java.util.List<?> types = (java.util.List<?>) pref.get("preferred_room_types");
                                if (!types.isEmpty()) {
                                    parts.add(com.avaroom.app.utils.RoomActionHelper.formatRoomType(String.valueOf(types.get(0))));
                                }
                            }
                            // Subtitle removed from profile edit button
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {}
                });
    }

    private void applyCachedProfileFallback() {
        if (!isAdded() || binding == null) return;
        String fullName = TokenManager.getUserName(requireContext());
        String email = TokenManager.getUserEmail(requireContext());
        if (binding.tvUserName != null && fullName != null && !fullName.isEmpty()) {
            binding.tvUserName.setText(fullName);
        }
        if (binding.tvUserEmail != null && email != null && !email.isEmpty()) {
            binding.tvUserEmail.setText(email);
        }
    }

    private String stringValue(Object value) {
        return value instanceof String ? ((String) value).trim() : "";
    }

    private void showMyRentedSheet(View v,
                                   @NonNull AppointmentResponse.AppointmentRoom firstRoom,
                                   @Nullable com.avaroom.app.data.model.response.RoommatePost activePost) {
        MyRentedRoomBottomSheet.show(requireContext(), firstRoom, activePost,
                new MyRentedRoomBottomSheet.Actions() {
                    @Override
                    public void onOpenCreateRoommatePost() {
                        openRoommatePostScreen(v, firstRoom, false);
                    }

                    @Override
                    public void onOpenEditRoommatePost() {
                        openRoommatePostScreen(v, firstRoom, true);
                    }

                    @Override
                    public void onConfirmCloseRoommatePost(@NonNull Runnable onClosedSuccess) {
                        String token = TokenManager.getToken(requireContext());
                        if (token == null || activePost == null) return;
                        roommateViewModel.updatePostStatus(token, activePost.getId(), firstRoom.getId(),
                                com.avaroom.app.data.model.response.RoommatePost.Status.CLOSED,
                                new RoommatePostViewModel.ActionCallback() {
                                    @Override
                                    public void onSuccess(@Nullable com.avaroom.app.data.model.response.RoommatePost post) {
                                        if (!isAdded()) return;
                                        onClosedSuccess.run();
                                        Toast.makeText(requireContext(), "Đã đóng tin tìm bạn ở ghép!", Toast.LENGTH_SHORT).show();
                                    }

                                    @Override
                                    public void onError(@NonNull String message) {
                                        if (!isAdded()) return;
                                        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                                    }
                                });
                    }

                    @Override
                    public void onViewAppointments() {
                        if (isAdded() && getView() != null) {
                            Navigation.findNavController(v).navigate(R.id.action_account_to_appointments);
                        }
                    }
                });
    }

    private void openRoommatePostScreen(View v, @Nullable AppointmentResponse.AppointmentRoom room, boolean isEdit) {
        if (!isAdded() || getView() == null || room == null) return;
        Bundle args = new Bundle();
        args.putLong("room_id", room.getId());
        args.putString("room_title", room.getTitle() != null ? room.getTitle() : "Phòng đang thuê");
        args.putString("room_address", room.getAddress() != null ? room.getAddress() : "");
        args.putLong("room_price", Math.round(room.getPrice()));
        args.putBoolean("is_edit_mode", isEdit);
        Navigation.findNavController(v).navigate(R.id.action_account_to_createRoommatePost, args);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}