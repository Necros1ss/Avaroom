package com.avaroom.app.ui.student;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.utils.TokenManager;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChangeAppointmentFragment extends Fragment {

    private long appointmentId = -1L;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_change_appointment, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (getArguments() != null) {
            appointmentId = getArguments().getLong("appointment_id", -1L);
        }

        View btnBack = view.findViewById(R.id.btn_back_change_appointment);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        }

        View tvKeepOld = view.findViewById(R.id.tv_keep_old_appointment);
        if (tvKeepOld != null) {
            tvKeepOld.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        }

        Button btnConfirm = view.findViewById(R.id.btn_confirm_reschedule);
        if (btnConfirm != null) {
            btnConfirm.setOnClickListener(v -> pickDateTimeAndReschedule(view, btnConfirm));
        }
    }

    private void pickDateTimeAndReschedule(View rootView, Button btnConfirm) {
        if (appointmentId <= 0) {
            Toast.makeText(requireContext(), "Không tìm thấy mã lịch hẹn", Toast.LENGTH_SHORT).show();
            return;
        }
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_MONTH, 1);

        DatePickerDialog datePickerDialog = new DatePickerDialog(requireContext(), (dp, year, month, day) -> {
            String dateStr = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day);
            new TimePickerDialog(requireContext(), (tp, hour, minute) -> {
                if (!isAdded() || getView() == null) return;
                if (hour >= 23) {
                    Toast.makeText(requireContext(), "Vui lòng chọn khung giờ trước 23:00", Toast.LENGTH_SHORT).show();
                    return;
                }
                Calendar nowCal = Calendar.getInstance();
                boolean isToday = year == nowCal.get(Calendar.YEAR)
                        && month == nowCal.get(Calendar.MONTH)
                        && day == nowCal.get(Calendar.DAY_OF_MONTH);
                if (isToday && (hour < nowCal.get(Calendar.HOUR_OF_DAY)
                        || (hour == nowCal.get(Calendar.HOUR_OF_DAY) && minute <= nowCal.get(Calendar.MINUTE)))) {
                    Toast.makeText(requireContext(), "Không thể chọn khung giờ đã qua", Toast.LENGTH_SHORT).show();
                    return;
                }
                String startStr = String.format(Locale.US, "%02d:%02d", hour, minute);
                String endStr = String.format(Locale.US, "%02d:%02d", hour + 1, minute);
                submitReschedule(rootView, btnConfirm, dateStr, startStr, endStr);
            }, 9, 0, true).show();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
        datePickerDialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        datePickerDialog.show();
    }

    private void submitReschedule(View rootView, Button btnConfirm, String dateStr, String startStr, String endStr) {
        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập lại", Toast.LENGTH_SHORT).show();
            return;
        }

        EditText etNote = rootView.findViewById(R.id.et_reschedule_note);
        String note = etNote != null && etNote.getText() != null ? etNote.getText().toString().trim() : "";

        Map<String, String> body = new HashMap<>();
        body.put("appointment_date", dateStr);
        body.put("start_time", startStr);
        body.put("end_time", endStr);
        boolean isLandlord = (getArguments() != null && getArguments().getBoolean("is_landlord", false))
                || "LANDLORD".equalsIgnoreCase(TokenManager.getUserRole(requireContext()));
        if (!note.isEmpty()) body.put(isLandlord ? "landlord_note" : "student_note", note);

        btnConfirm.setEnabled(false);
        Call<ApiResponse<Map<String, Object>>> call = isLandlord
                ? RetrofitClient.getApiService().rescheduleLandlordAppointment(token, appointmentId, body)
                : RetrofitClient.getApiService().rescheduleStudentAppointment(token, appointmentId, body);
        call.enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded() || getView() == null) return;
                        btnConfirm.setEnabled(true);
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Toast.makeText(requireContext(), "Đổi lịch hẹn thành công!", Toast.LENGTH_SHORT).show();
                            Navigation.findNavController(rootView).navigateUp();
                        } else {
                            String msg = (response.body() != null && response.body().getMessage() != null)
                                    ? response.body().getMessage()
                                    : "Không thể đổi lịch hẹn (" + response.code() + ")";
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!isAdded() || getView() == null) return;
                        btnConfirm.setEnabled(true);
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }
}
