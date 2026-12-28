package com.avaroom.app.ui.student;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.AppointmentResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.utils.TokenManager;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChangeAppointmentFragment extends Fragment {

    private static final String[][] TIME_SLOTS = {
            {"08:00", "09:00"},
            {"09:00", "10:00"},
            {"10:00", "11:00"},
            {"14:00", "15:00"},
            {"15:00", "16:00"},
            {"16:00", "17:00"},
            {"17:00", "18:00"},
            {"18:00", "19:00"},
            {"19:00", "20:00"},
    };

    private long appointmentId = -1L;
    private long roomId = -1L;
    private boolean isLandlord = false;

    private final List<Calendar> availableDates = new ArrayList<>();
    private final Set<String> occupiedStartTimes = new HashSet<>();
    private int selectedDateIndex = 0;
    private int selectedSlotIndex = -1;

    private LinearLayout layoutDateChips;
    private LinearLayout layoutTimeSlots;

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
        isLandlord = (getArguments() != null && getArguments().getBoolean("is_landlord", false))
                || "LANDLORD".equalsIgnoreCase(TokenManager.getUserRole(requireContext()));

        layoutDateChips = view.findViewById(R.id.layout_date_chips);
        layoutTimeSlots = view.findViewById(R.id.layout_time_slots);

        View btnBack = view.findViewById(R.id.btn_back_change_appointment);
        if (btnBack != null) btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        View tvKeepOld = view.findViewById(R.id.tv_keep_old_appointment);
        if (tvKeepOld != null) tvKeepOld.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        setupReasonSection(view);
        initAvailableDates();
        renderDateChips();
        renderTimeSlots();
        loadCurrentAppointment(view);

        Button btnConfirm = view.findViewById(R.id.btn_confirm_reschedule);
        if (btnConfirm != null) {
            btnConfirm.setOnClickListener(v -> submitSelectedSlot(view, btnConfirm));
        }
    }

    private void setupReasonSection(View root) {
        EditText etNote = root.findViewById(R.id.et_reschedule_note);
        TextView tvCounter = root.findViewById(R.id.tv_note_counter);
        TextView chip1 = root.findViewById(R.id.chip_reason_1);
        TextView chip2 = root.findViewById(R.id.chip_reason_2);

        if (etNote != null && tvCounter != null) {
            etNote.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(Editable s) {
                    tvCounter.setText((s != null ? s.length() : 0) + "/300 ký tự");
                }
            });
        }

        View.OnClickListener pickReason = v -> {
            if (!(v instanceof TextView) || etNote == null) return;
            String text = ((TextView) v).getText().toString();
            etNote.setText(text);
            etNote.setSelection(text.length());
            styleReasonChip(chip1, v == chip1);
            styleReasonChip(chip2, v == chip2);
        };
        if (chip1 != null) chip1.setOnClickListener(pickReason);
        if (chip2 != null) chip2.setOnClickListener(pickReason);
    }

    private void styleReasonChip(@Nullable TextView chip, boolean selected) {
        if (chip == null || !isAdded()) return;
        if (selected) {
            chip.setBackgroundResource(R.drawable.student_landlord_tab_active);
            chip.setBackgroundTintList(ColorStateList.valueOf(0xFF030813));
            chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.student_white));
        } else {
            chip.setBackgroundResource(R.drawable.student_bg_chip_outline);
            chip.setBackgroundTintList(null);
            chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.student_text_primary));
        }
    }

    private void loadCurrentAppointment(View root) {
        if (appointmentId <= 0) return;
        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) return;

        Call<ApiResponse<AppointmentResponse>> call = isLandlord
                ? RetrofitClient.getApiService().getLandlordAppointmentDetail(token, appointmentId)
                : RetrofitClient.getApiService().getStudentAppointmentDetail(token, appointmentId);

        call.enqueue(new Callback<ApiResponse<AppointmentResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<AppointmentResponse>> call,
                                   @NonNull Response<ApiResponse<AppointmentResponse>> response) {
                if (!isAdded() || getView() == null) return;
                if (!response.isSuccessful() || response.body() == null || response.body().getData() == null) return;
                AppointmentResponse appt = response.body().getData();

                TextView tvCode = root.findViewById(R.id.tv_old_appt_code);
                TextView tvTitle = root.findViewById(R.id.tv_old_appt_room_title);
                TextView tvDatetime = root.findViewById(R.id.tv_old_appt_datetime);
                TextView tvAvatar = root.findViewById(R.id.tv_old_appt_partner_avatar);
                TextView tvPartner = root.findViewById(R.id.tv_old_appt_partner_name);

                if (tvCode != null) tvCode.setText("#AVR-" + appt.getId());
                if (appt.getRoom() != null) {
                    roomId = appt.getRoom().getId();
                    if (tvTitle != null && appt.getRoom().getTitle() != null) {
                        tvTitle.setText(appt.getRoom().getTitle());
                    }
                }
                if (tvDatetime != null) {
                    String start = appt.getStartTime() != null && appt.getStartTime().length() >= 5
                            ? appt.getStartTime().substring(0, 5) : "--:--";
                    String date = appt.getAppointmentDate() != null ? appt.getAppointmentDate() : "";
                    tvDatetime.setText("🕒 " + start + " • " + date);
                }
                String partnerName = isLandlord
                        ? (appt.getStudent() != null ? appt.getStudent().getFullName() : "Sinh viên")
                        : (appt.getLandlord() != null ? appt.getLandlord().getFullName() : "Chủ trọ");
                if (partnerName == null || partnerName.trim().isEmpty()) {
                    partnerName = isLandlord ? "Sinh viên" : "Chủ trọ";
                }
                if (tvPartner != null) {
                    tvPartner.setText(partnerName + (isLandlord ? " • Sinh viên đặt lịch" : " • Chủ trọ"));
                }
                if (tvAvatar != null) {
                    tvAvatar.setText(initials(partnerName));
                }

                fetchOccupiedSlotsForSelectedDate();
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<AppointmentResponse>> call, @NonNull Throwable t) {}
        });
    }

    private void initAvailableDates() {
        availableDates.clear();
        for (int i = 0; i < 7; i++) {
            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.DAY_OF_MONTH, i);
            availableDates.add(cal);
        }
        selectedDateIndex = 0;
    }

    private void renderDateChips() {
        if (!isAdded() || layoutDateChips == null) return;
        layoutDateChips.removeAllViews();
        float d = getResources().getDisplayMetrics().density;
        int w = Math.round(74 * d);
        int h = Math.round(80 * d);
        int gap = Math.round(8 * d);

        for (int i = 0; i < availableDates.size(); i++) {
            final int idx = i;
            Calendar cal = availableDates.get(i);
            boolean selected = (i == selectedDateIndex);

            LinearLayout chip = new LinearLayout(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
            lp.setMarginEnd(gap);
            chip.setLayoutParams(lp);
            chip.setGravity(Gravity.CENTER);
            chip.setOrientation(LinearLayout.VERTICAL);

            if (selected) {
                chip.setBackgroundResource(R.drawable.student_landlord_tab_active);
                chip.setBackgroundTintList(ColorStateList.valueOf(0xFF030813));
            } else {
                chip.setBackgroundResource(R.drawable.student_detail_bg_card_highlight);
                chip.setBackgroundTintList(null);
            }

            TextView tvDow = new TextView(requireContext());
            tvDow.setText(dayOfWeekLabel(cal.get(Calendar.DAY_OF_WEEK)));
            tvDow.setTextSize(10f);
            tvDow.setTextColor(selected ? 0xFF94A3B8 : ContextCompat.getColor(requireContext(), R.color.student_text_muted));
            tvDow.setGravity(Gravity.CENTER);

            TextView tvDay = new TextView(requireContext());
            tvDay.setText(String.valueOf(cal.get(Calendar.DAY_OF_MONTH)));
            tvDay.setTextSize(20f);
            tvDay.setTypeface(null, android.graphics.Typeface.BOLD);
            tvDay.setTextColor(selected ? 0xFFFFFFFF : ContextCompat.getColor(requireContext(), R.color.student_text_primary));
            tvDay.setGravity(Gravity.CENTER);

            TextView tvSub = new TextView(requireContext());
            String sub = i == 0 ? "Hôm nay" : (i == 1 ? "Ngày mai" : "Tháng " + (cal.get(Calendar.MONTH) + 1));
            tvSub.setText(sub);
            tvSub.setTextSize(10f);
            tvSub.setTextColor(selected ? 0xFFFCA5A5 : ContextCompat.getColor(requireContext(), R.color.student_text_secondary));
            tvSub.setGravity(Gravity.CENTER);

            chip.addView(tvDow);
            chip.addView(tvDay);
            chip.addView(tvSub);
            chip.setOnClickListener(v -> {
                selectedDateIndex = idx;
                selectedSlotIndex = -1;
                renderDateChips();
                fetchOccupiedSlotsForSelectedDate();
                renderTimeSlots();
            });
            layoutDateChips.addView(chip);
        }
    }

    private void fetchOccupiedSlotsForSelectedDate() {
        occupiedStartTimes.clear();
        if (isLandlord || roomId <= 0 || selectedDateIndex < 0 || selectedDateIndex >= availableDates.size()) return;
        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) return;

        String dateStr = formatDate(availableDates.get(selectedDateIndex));
        RetrofitClient.getApiService().getOccupiedSlots(token, roomId, dateStr)
                .enqueue(new Callback<AppointmentResponse.OccupiedSlotsData>() {
                    @Override
                    public void onResponse(@NonNull Call<AppointmentResponse.OccupiedSlotsData> call,
                                           @NonNull Response<AppointmentResponse.OccupiedSlotsData> response) {
                        if (!isAdded() || layoutTimeSlots == null) return;
                        occupiedStartTimes.clear();
                        if (response.isSuccessful() && response.body() != null && response.body().getOccupiedSlots() != null) {
                            for (AppointmentResponse.OccupiedSlotResponse slot : response.body().getOccupiedSlots()) {
                                if (slot != null && slot.getStartTime() != null && slot.getStartTime().length() >= 5) {
                                    occupiedStartTimes.add(slot.getStartTime().substring(0, 5));
                                }
                            }
                        }
                        renderTimeSlots();
                    }

                    @Override
                    public void onFailure(@NonNull Call<AppointmentResponse.OccupiedSlotsData> call, @NonNull Throwable t) {}
                });
    }

    private void renderTimeSlots() {
        if (!isAdded() || layoutTimeSlots == null) return;
        layoutTimeSlots.removeAllViews();
        float d = getResources().getDisplayMetrics().density;
        int pad = Math.round(12 * d);
        int gap = Math.round(8 * d);

        Calendar now = Calendar.getInstance();
        Calendar selectedCal = availableDates.get(selectedDateIndex);
        boolean isToday = selectedCal.get(Calendar.YEAR) == now.get(Calendar.YEAR)
                && selectedCal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR);
        int currentMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);

        for (int i = 0; i < TIME_SLOTS.length; i++) {
            final int idx = i;
            String start = TIME_SLOTS[i][0];
            String end = TIME_SLOTS[i][1];
            int slotMinutes = Integer.parseInt(start.substring(0, 2)) * 60 + Integer.parseInt(start.substring(3, 5));

            boolean isPast = isToday && slotMinutes <= currentMinutes;
            boolean isOccupied = occupiedStartTimes.contains(start);
            boolean disabled = isPast || isOccupied;
            boolean selected = !disabled && (i == selectedSlotIndex);

            LinearLayout row = new LinearLayout(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, gap);
            row.setLayoutParams(lp);
            row.setPadding(pad, pad, pad, pad);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setOrientation(LinearLayout.HORIZONTAL);

            if (selected) {
                row.setBackgroundResource(R.drawable.student_landlord_tab_active);
                row.setBackgroundTintList(ColorStateList.valueOf(0xFF030813));
            } else if (disabled) {
                row.setBackgroundResource(R.drawable.student_bg_chip_outline);
                row.setBackgroundTintList(ColorStateList.valueOf(0xFFF1F5F9));
                row.setAlpha(0.6f);
            } else {
                row.setBackgroundResource(R.drawable.student_bg_chip_outline);
                row.setBackgroundTintList(null);
            }

            LinearLayout left = new LinearLayout(requireContext());
            left.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            left.setOrientation(LinearLayout.VERTICAL);

            TextView tvSlot = new TextView(requireContext());
            tvSlot.setText(start + " - " + end);
            tvSlot.setTextSize(13f);
            tvSlot.setTypeface(null, android.graphics.Typeface.BOLD);
            tvSlot.setTextColor(selected ? 0xFFFFFFFF
                    : (disabled ? ContextCompat.getColor(requireContext(), R.color.student_text_muted)
                    : ContextCompat.getColor(requireContext(), R.color.student_text_primary)));

            TextView tvSub = new TextView(requireContext());
            tvSub.setTextSize(11f);
            if (isPast) {
                tvSub.setText("Đã qua giờ");
                tvSub.setTextColor(ContextCompat.getColor(requireContext(), R.color.student_text_muted));
            } else if (isOccupied) {
                tvSub.setText("✕ Trùng lịch xem");
                tvSub.setTextColor(ContextCompat.getColor(requireContext(), R.color.student_accent_red));
            } else {
                tvSub.setText("✓ Khung giờ trống");
                tvSub.setTextColor(selected ? 0xFF34D399
                        : ContextCompat.getColor(requireContext(), R.color.student_landlord_accent_green));
            }

            left.addView(tvSlot);
            left.addView(tvSub);
            row.addView(left);

            if (selected) {
                TextView check = new TextView(requireContext());
                check.setText("✓");
                check.setTextColor(0xFFFFFFFF);
                check.setTextSize(14f);
                check.setTypeface(null, android.graphics.Typeface.BOLD);
                row.addView(check);
            }

            if (!disabled) {
                row.setOnClickListener(v -> {
                    selectedSlotIndex = idx;
                    renderTimeSlots();
                });
            }
            layoutTimeSlots.addView(row);
        }
    }

    private void submitSelectedSlot(View rootView, Button btnConfirm) {
        if (appointmentId <= 0) {
            Toast.makeText(requireContext(), "Không tìm thấy mã lịch hẹn", Toast.LENGTH_SHORT).show();
            return;
        }
        if (selectedSlotIndex < 0 || selectedSlotIndex >= TIME_SLOTS.length) {
            Toast.makeText(requireContext(), "Vui lòng chọn khung giờ mới", Toast.LENGTH_SHORT).show();
            return;
        }

        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập lại", Toast.LENGTH_SHORT).show();
            return;
        }

        String dateStr = formatDate(availableDates.get(selectedDateIndex));
        String startStr = TIME_SLOTS[selectedSlotIndex][0];
        String endStr = TIME_SLOTS[selectedSlotIndex][1];

        EditText etNote = rootView.findViewById(R.id.et_reschedule_note);
        String note = etNote != null && etNote.getText() != null ? etNote.getText().toString().trim() : "";

        Map<String, String> body = new HashMap<>();
        body.put("appointment_date", dateStr);
        body.put("start_time", startStr);
        body.put("end_time", endStr);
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
                Toast.makeText(requireContext(), "Lỗi kết nối tới server", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private static String formatDate(Calendar cal) {
        return String.format(Locale.US, "%04d-%02d-%02d",
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));
    }

    private static String dayOfWeekLabel(int dow) {
        switch (dow) {
            case Calendar.SUNDAY: return "CN";
            case Calendar.MONDAY: return "THỨ 2";
            case Calendar.TUESDAY: return "THỨ 3";
            case Calendar.WEDNESDAY: return "THỨ 4";
            case Calendar.THURSDAY: return "THỨ 5";
            case Calendar.FRIDAY: return "THỨ 6";
            case Calendar.SATURDAY: return "THỨ 7";
            default: return "";
        }
    }

    private static String initials(String name) {
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) return "AV";
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.getDefault());
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase(Locale.getDefault());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        layoutDateChips = null;
        layoutTimeSlots = null;
    }
}
