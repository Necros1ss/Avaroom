package com.avaroom.app.ui.landlord;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.AppointmentResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.utils.RoomActionHelper;
import com.avaroom.app.utils.TokenManager;
import java.text.NumberFormat;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AppointmentDetailFragment extends Fragment {

    private long appointmentId = -1L;
    private AppointmentResponse currentAppt = null;
    private String currentStudentPhone = null;
    private TextView tvStatus, tvCode, tvTime, tvRoomCode, tvRoomTitle, tvRoomPrice;
    private TextView tvStudentName, tvStudentPhone, tvStudentNote;
    private View layoutBottomActions, layoutPendingActions, btnCompleteDetail, btnMarkRentedDetail;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_appointment_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        View btnBack = view.findViewById(R.id.btn_back_appt_detail);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        }

        tvStatus = view.findViewById(R.id.tv_detail_appt_status);
        tvCode = view.findViewById(R.id.tv_detail_appt_code);
        tvTime = view.findViewById(R.id.tv_detail_appt_time);
        tvRoomCode = view.findViewById(R.id.tv_detail_room_code);
        tvRoomTitle = view.findViewById(R.id.tv_detail_room_title);
        tvRoomPrice = view.findViewById(R.id.tv_detail_room_price);
        tvStudentName = view.findViewById(R.id.tv_detail_student_name);
        tvStudentPhone = view.findViewById(R.id.tv_detail_student_phone);
        tvStudentNote = view.findViewById(R.id.tv_detail_student_note);
        layoutBottomActions = view.findViewById(R.id.layout_bottom_actions);
        layoutPendingActions = view.findViewById(R.id.layout_pending_actions);
        btnCompleteDetail = view.findViewById(R.id.btn_complete_detail);
        btnMarkRentedDetail = view.findViewById(R.id.btn_mark_rented_detail);

        if (getArguments() != null) {
            appointmentId = getArguments().getLong("appointment_id", -1L);
        }

        View btnConfirm = view.findViewById(R.id.btn_confirm_detail);
        if (btnConfirm != null) {
            btnConfirm.setOnClickListener(v -> confirmAppointment(v));
        }

        View btnReject = view.findViewById(R.id.btn_reject_detail);
        if (btnReject != null) {
            btnReject.setOnClickListener(v -> showRejectDialog(v));
        }

        if (btnCompleteDetail != null) {
            btnCompleteDetail.setOnClickListener(v -> showCompleteDialog());
        }

        if (btnMarkRentedDetail != null) {
            btnMarkRentedDetail.setOnClickListener(v -> showMarkRentedDialog());
        }

        View btnCall = view.findViewById(R.id.btn_detail_call);
        if (btnCall != null) {
            btnCall.setOnClickListener(v -> {
                if (currentStudentPhone != null && !currentStudentPhone.trim().isEmpty()) {
                    startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + currentStudentPhone.trim())));
                } else {
                    Toast.makeText(requireContext(), "Chưa có số điện thoại sinh viên", Toast.LENGTH_SHORT).show();
                }
            });
        }

        View btnChat = view.findViewById(R.id.btn_detail_chat);
        if (btnChat != null) {
            btnChat.setOnClickListener(v -> openChatWithStudent());
        }

        if (appointmentId > 0) {
            loadAppointmentDetail();
        } else {
            Toast.makeText(requireContext(), "Không tìm thấy mã lịch hẹn", Toast.LENGTH_SHORT).show();
        }
    }

    private void loadAppointmentDetail() {
        String token = TokenManager.getToken(requireContext());
        if (token == null) return;

        RetrofitClient.getApiService().getLandlordAppointmentDetail(token, appointmentId)
                .enqueue(new Callback<ApiResponse<AppointmentResponse>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<AppointmentResponse>> call,
                                           @NonNull Response<ApiResponse<AppointmentResponse>> response) {
                        if (!isAdded()) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            bindDetail(response.body().getData());
                        } else {
                            String msg = (response.body() != null && response.body().getMessage() != null)
                                    ? response.body().getMessage()
                                    : "Không thể tải chi tiết lịch hẹn (" + response.code() + ")";
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<AppointmentResponse>> call, @NonNull Throwable t) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void bindDetail(AppointmentResponse appt) {
        currentAppt = appt;
        if (tvCode != null) tvCode.setText("#AVR-TOUR-" + appt.getId());
        String formattedTime = com.avaroom.app.utils.RoomActionHelper.formatShortTime(appt.getStartTime());
        if (tvTime != null) tvTime.setText(formattedTime + " • " + (appt.getAppointmentDate() != null ? appt.getAppointmentDate() : ""));

        String status = appt.getStatus() != null ? appt.getStatus().toUpperCase() : "PENDING";
        if (tvStatus != null) tvStatus.setText(com.avaroom.app.utils.RoomActionHelper.formatAppointmentStatus(status));
        boolean isPending = "PENDING".equals(status);
        boolean isConfirmed = "CONFIRMED".equals(status);
        boolean isCompleted = "COMPLETED".equals(status);
        boolean alreadyRented = appt.isRentedByStudent();
        boolean canMarkRented = (isConfirmed || isCompleted) && !alreadyRented;
        if (layoutBottomActions != null) {
            layoutBottomActions.setVisibility((isPending || isConfirmed || canMarkRented) ? View.VISIBLE : View.GONE);
        }
        if (layoutPendingActions != null) {
            layoutPendingActions.setVisibility(isPending ? View.VISIBLE : View.GONE);
        }
        if (btnCompleteDetail != null) {
            btnCompleteDetail.setVisibility(isConfirmed ? View.VISIBLE : View.GONE);
        }
        if (btnMarkRentedDetail != null) {
            btnMarkRentedDetail.setVisibility(canMarkRented ? View.VISIBLE : View.GONE);
        }

        if (appt.getRoom() != null) {
            if (tvRoomCode != null) tvRoomCode.setText("MÃ PHÒNG: #AVR-" + appt.getRoom().getId());
            if (tvRoomTitle != null) tvRoomTitle.setText(appt.getRoom().getTitle());
            if (tvRoomPrice != null) {
                String formatted = NumberFormat.getNumberInstance(new Locale("vi", "VN")).format((long) appt.getRoom().getPrice());
                tvRoomPrice.setText("Giá thuê: " + formatted + "đ/tháng");
            }
        }

        if (appt.getStudent() != null) {
            currentStudentPhone = appt.getStudent().getPhoneNumber();
            if (tvStudentName != null) tvStudentName.setText(appt.getStudent().getFullName());
            String contact = appt.getStudent().getPhoneNumber() != null ? appt.getStudent().getPhoneNumber() : "";
            if (appt.getStudent().getEmail() != null && !appt.getStudent().getEmail().isEmpty()) {
                contact = contact.isEmpty() ? appt.getStudent().getEmail() : contact + " • " + appt.getStudent().getEmail();
            }
            if (tvStudentPhone != null) tvStudentPhone.setText(contact);
        }

        if (tvStudentNote != null) {
            String note = appt.getStudentNote();
            tvStudentNote.setText(note != null && !note.isEmpty() ? "Ghi chú: " + note : "Không có ghi chú");
        }
    }

    private void confirmAppointment(View navView) {
        String token = TokenManager.getToken(requireContext());
        if (token == null || appointmentId <= 0) return;

        RetrofitClient.getApiService().confirmAppointment(token, appointmentId)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded()) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Toast.makeText(requireContext(), "Đã xác nhận lịch hẹn xem phòng thành công!", Toast.LENGTH_LONG).show();
                            Navigation.findNavController(navView).navigateUp();
                        } else {
                            String msg = (response.body() != null && response.body().getMessage() != null)
                                    ? response.body().getMessage()
                                    : "Xác nhận thất bại (" + response.code() + ")";
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void showRejectDialog(View navView) {
        EditText input = new EditText(requireContext());
        input.setHint("Nhập lý do từ chối (tùy chọn)");

        new AlertDialog.Builder(requireContext())
                .setTitle("Từ chối lịch hẹn")
                .setView(input)
                .setPositiveButton("Từ chối", (dialog, which) ->
                        rejectAppointment(navView, input.getText().toString().trim()))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void rejectAppointment(View navView, String reason) {
        String token = TokenManager.getToken(requireContext());
        if (token == null || appointmentId <= 0) return;

        Map<String, String> body = Collections.singletonMap("rejection_reason", reason);
        RetrofitClient.getApiService().rejectAppointment(token, appointmentId, body)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded()) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Toast.makeText(requireContext(), "Đã từ chối lịch hẹn xem phòng", Toast.LENGTH_SHORT).show();
                            Navigation.findNavController(navView).navigateUp();
                        } else {
                            String msg = (response.body() != null && response.body().getMessage() != null)
                                    ? response.body().getMessage()
                                    : "Từ chối thất bại (" + response.code() + ")";
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void openChatWithStudent() {
        if (currentAppt == null || currentAppt.getStudent() == null || currentAppt.getStudent().getId() <= 0) {
            Toast.makeText(requireContext(), "Chưa tải xong thông tin sinh viên", Toast.LENGTH_SHORT).show();
            return;
        }
        long studentId = currentAppt.getStudent().getId();
        long roomId = currentAppt.getRoom() != null ? currentAppt.getRoom().getId() : -1L;
        String studentName = currentAppt.getStudent().getFullName();
        String roomTitle = currentAppt.getRoom() != null ? currentAppt.getRoom().getTitle() : "";
        RoomActionHelper.openChatWithStudent(
                this, studentId, roomId, studentName, currentStudentPhone, roomTitle,
                R.id.action_appointmentDetail_to_chat);
    }

    private void showCompleteDialog() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Xác nhận hoàn thành")
                .setMessage("Đánh dấu sinh viên đã hoàn thành buổi xem phòng này?")
                .setPositiveButton("Hoàn thành", (dialog, which) -> completeAppointment())
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void completeAppointment() {
        String token = TokenManager.getToken(requireContext());
        if (token == null || appointmentId <= 0) return;

        if (btnCompleteDetail != null) btnCompleteDetail.setEnabled(false);
        RetrofitClient.getApiService().completeAppointment(token, appointmentId)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded()) return;
                        if (btnCompleteDetail != null) btnCompleteDetail.setEnabled(true);
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Toast.makeText(requireContext(), "Đã đánh dấu hoàn thành lịch hẹn!", Toast.LENGTH_SHORT).show();
                            loadAppointmentDetail();
                        } else {
                            String msg = (response.body() != null && response.body().getMessage() != null)
                                    ? response.body().getMessage()
                                    : "Cập nhật thất bại (" + response.code() + ")";
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!isAdded()) return;
                        if (btnCompleteDetail != null) btnCompleteDetail.setEnabled(true);
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        tvStatus = null;
        tvCode = null;
        tvTime = null;
        tvRoomCode = null;
        tvRoomTitle = null;
        tvRoomPrice = null;
        tvStudentName = null;
        tvStudentPhone = null;
        tvStudentNote = null;
        layoutBottomActions = null;
        layoutPendingActions = null;
        btnCompleteDetail = null;
        btnMarkRentedDetail = null;
    }

    private void showMarkRentedDialog() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Xác nhận đã cho thuê phòng")
                .setMessage("Xác nhận sinh viên này đã ký hợp đồng và thuê phòng?")
                .setPositiveButton("Xác nhận", (dialog, which) -> markAppointmentRented())
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void markAppointmentRented() {
        String token = TokenManager.getToken(requireContext());
        if (token == null || appointmentId <= 0) return;

        if (btnMarkRentedDetail != null) btnMarkRentedDetail.setEnabled(false);
        RetrofitClient.getApiService().markAppointmentRented(token, appointmentId)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded()) return;
                        if (btnMarkRentedDetail != null) btnMarkRentedDetail.setEnabled(true);
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Toast.makeText(requireContext(), "Đã xác nhận cho thuê phòng thành công!", Toast.LENGTH_SHORT).show();
                            loadAppointmentDetail();
                        } else {
                            String msg = (response.body() != null && response.body().getMessage() != null)
                                    ? response.body().getMessage()
                                    : "Xác nhận thất bại (" + response.code() + ")";
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!isAdded()) return;
                        if (btnMarkRentedDetail != null) btnMarkRentedDetail.setEnabled(true);
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }
}
