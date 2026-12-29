package com.avaroom.app.ui.landlord;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.AppointmentResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.utils.TokenManager;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LandlordAppointmentsFragment extends Fragment {

    private LinearLayout[] dayLayouts;
    private final String[] weekDates = new String[7];
    private final String[] dayLabels = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};
    private final List<AppointmentResponse> allAppointments = new ArrayList<>();
    private int selectedDayIndex = -1;
    private View progressAppointments, layoutEmptyAppts;
    private TextView tvKpiViewing, tvKpiHold, btnToggleDay, btnToggleWeek;
    private RecyclerView rvAppointments;
    private LandlordAppointmentAdapter adapter;
    @Nullable
    private Call<ApiResponse<List<AppointmentResponse>>> activeAppointmentsCall;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_landlord_appointments, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        View btnBack = view.findViewById(R.id.btn_back_landlord_appts);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        }

        dayLayouts = new LinearLayout[]{
                view.findViewById(R.id.day_t2),
                view.findViewById(R.id.day_t3),
                view.findViewById(R.id.day_t4),
                view.findViewById(R.id.day_t5),
                view.findViewById(R.id.day_t6),
                view.findViewById(R.id.day_t7),
                view.findViewById(R.id.day_cn)
        };

        progressAppointments = view.findViewById(R.id.progress_appointments);
        rvAppointments = view.findViewById(R.id.rv_landlord_appointments);
        layoutEmptyAppts = view.findViewById(R.id.layout_empty_appointments);
        tvKpiViewing = view.findViewById(R.id.tv_kpi_viewing_count);
        tvKpiHold = view.findViewById(R.id.tv_kpi_hold_count);
        btnToggleDay = view.findViewById(R.id.btn_toggle_day);
        btnToggleWeek = view.findViewById(R.id.btn_toggle_week);

        if (btnToggleDay != null && btnToggleWeek != null) {
            btnToggleDay.setOnClickListener(v -> {
                int dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
                selectedDayIndex = (dow == Calendar.SUNDAY) ? 6 : (dow - Calendar.MONDAY);
                updateToggleStyle(true);
                renderWeekStrip();
                applyDateFilter();
            });
            btnToggleWeek.setOnClickListener(v -> {
                selectedDayIndex = -1;
                updateToggleStyle(false);
                renderWeekStrip();
                applyDateFilter();
            });
            updateToggleStyle(false);
        }

        adapter = new LandlordAppointmentAdapter(new LandlordAppointmentAdapter.OnAppointmentActionListener() {
            @Override
            public void onItemClick(AppointmentResponse appt) {
                if (getView() != null) {
                    Bundle args = new Bundle();
                    args.putLong("appointment_id", appt.getId());
                    Navigation.findNavController(getView()).navigate(R.id.action_appointments_to_detail, args);
                }
            }

            @Override
            public void onConfirmClick(AppointmentResponse appt, int position) {
                confirmAppointment(appt.getId(), position);
            }

            @Override
            public void onRejectClick(AppointmentResponse appt, int position) {
                showRejectDialog(appt.getId(), position);
            }

            @Override
            public void onCallClick(AppointmentResponse appt) {
                String phone = appt.getStudent() != null ? appt.getStudent().getPhoneNumber() : null;
                if (phone != null && !phone.trim().isEmpty()) {
                    startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.trim())));
                } else {
                    Toast.makeText(requireContext(), "Chưa có số điện thoại sinh viên", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onChatClick(AppointmentResponse appt) {
                if (getView() == null) return;
                long studentId = appt.getStudent() != null ? appt.getStudent().getId() : -1L;
                if (studentId > 0) {
                    long roomId = appt.getRoom() != null ? appt.getRoom().getId() : -1L;
                    String studentName = appt.getStudent().getFullName();
                    String studentPhone = appt.getStudent().getPhoneNumber();
                    String roomTitle = appt.getRoom() != null ? appt.getRoom().getTitle() : "";
                    com.avaroom.app.utils.RoomActionHelper.openChatWithStudent(
                            LandlordAppointmentsFragment.this,
                            studentId, roomId, studentName, studentPhone, roomTitle,
                            R.id.landlordChatFragment);
                } else {
                    Navigation.findNavController(getView()).navigate(R.id.landlordChatListFragment);
                }
            }

            @Override
            public void onDirectionsClick(AppointmentResponse appt) {
                String addr = appt.getRoom() != null && appt.getRoom().getAddress() != null
                        ? appt.getRoom().getAddress()
                        : (appt.getRoom() != null ? appt.getRoom().getTitle() : "");
                if (addr != null && !addr.trim().isEmpty()) {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(addr.trim()))));
                }
            }

            @Override
            public void onRescheduleClick(AppointmentResponse appt) {
                if (getView() != null) {
                    Bundle args = new Bundle();
                    args.putLong("appointment_id", appt.getId());
                    args.putBoolean("is_landlord", true);
                    Navigation.findNavController(getView()).navigate(R.id.action_appointments_to_reschedule, args);
                }
            }
        });
        rvAppointments.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvAppointments.setAdapter(adapter);

        for (int i = 0; i < dayLayouts.length; i++) {
            final int idx = i;
            if (dayLayouts[i] != null) {
                dayLayouts[i].setOnClickListener(v -> {
                    selectedDayIndex = (selectedDayIndex == idx) ? -1 : idx;
                    renderWeekStrip();
                    applyDateFilter();
                });
            }
        }
        buildWeekDates(Calendar.getInstance());
        renderWeekStrip();
    }

    @Override
    public void onResume() {
        super.onResume();
        fetchAppointments();
    }

    private void fetchAppointments() {
        String token = TokenManager.getToken(requireContext());
        if (token == null) {
            showLoading(false);
            showEmpty(true);
            return;
        }

        showLoading(true);
        fetchAppointmentsPage(token, 1, new ArrayList<>());
    }

    private void fetchAppointmentsPage(String token, int page, List<AppointmentResponse> accumulated) {
        final int pageLimit = 50;
        final int maxPages = 5;
        if (page == 1 && activeAppointmentsCall != null) {
            activeAppointmentsCall.cancel();
            activeAppointmentsCall = null;
        }
        Call<ApiResponse<List<AppointmentResponse>>> call = RetrofitClient.getApiService()
                .getLandlordAppointments(token, page, pageLimit);
        activeAppointmentsCall = call;
        call.enqueue(new Callback<ApiResponse<List<AppointmentResponse>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<AppointmentResponse>>> call,
                                   @NonNull Response<ApiResponse<List<AppointmentResponse>>> response) {
                if (call != activeAppointmentsCall || !isAdded() || getView() == null || adapter == null) return;
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    List<AppointmentResponse> data = response.body().getData();
                    if (data != null) accumulated.addAll(data);
                    Integer totalPages = response.body().getTotalPages();
                    if (totalPages != null && page < totalPages && page < maxPages) {
                        fetchAppointmentsPage(token, page + 1, accumulated);
                        return;
                    }
                    activeAppointmentsCall = null;
                    showLoading(false);
                    allAppointments.clear();
                    allAppointments.addAll(accumulated);
                    syncWeekToAppointments();
                    renderWeekStrip();
                    applyDateFilter();
                } else {
                    activeAppointmentsCall = null;
                    showLoading(false);
                    showEmpty(adapter.getItemCount() == 0);
                    Toast.makeText(requireContext(), "Không thể tải lịch hẹn (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<AppointmentResponse>>> call, @NonNull Throwable t) {
                if (call.isCanceled() || call != activeAppointmentsCall || !isAdded() || getView() == null || adapter == null) return;
                activeAppointmentsCall = null;
                showLoading(false);
                showEmpty(adapter.getItemCount() == 0);
                Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void confirmAppointment(long appointmentId, int position) {
        String token = TokenManager.getToken(requireContext());
        if (token == null) return;

        RetrofitClient.getApiService().confirmAppointment(token, appointmentId).enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                   @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                if (!isAdded()) return;
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    adapter.updateStatusAt(position, "CONFIRMED");
                    Toast.makeText(requireContext(), "Đã xác nhận lịch hẹn thành công!", Toast.LENGTH_SHORT).show();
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

    private void showRejectDialog(long appointmentId, int position) {
        EditText input = new EditText(requireContext());
        input.setHint("Nhập lý do từ chối (tùy chọn)");

        new AlertDialog.Builder(requireContext())
                .setTitle("Từ chối lịch hẹn")
                .setView(input)
                .setPositiveButton("Từ chối", (dialog, which) ->
                        rejectAppointment(appointmentId, position, input.getText().toString().trim()))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void rejectAppointment(long appointmentId, int position, String reason) {
        String token = TokenManager.getToken(requireContext());
        if (token == null) return;

        Map<String, String> body = Collections.singletonMap("rejection_reason", reason);
        RetrofitClient.getApiService().rejectAppointment(token, appointmentId, body).enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                   @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                if (!isAdded()) return;
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    adapter.updateStatusAt(position, "REJECTED");
                    Toast.makeText(requireContext(), "Đã từ chối lịch hẹn", Toast.LENGTH_SHORT).show();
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

    private void showLoading(boolean loading) {
        if (progressAppointments != null) progressAppointments.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (loading) {
            rvAppointments.setVisibility(View.GONE);
            layoutEmptyAppts.setVisibility(View.GONE);
        }
    }

    private void showEmpty(boolean empty) {
        if (layoutEmptyAppts != null) layoutEmptyAppts.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (rvAppointments != null) rvAppointments.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    private void buildWeekDates(Calendar anchor) {
        Calendar cal = (Calendar) anchor.clone();
        cal.setFirstDayOfWeek(Calendar.MONDAY);
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        for (int i = 0; i < 7; i++) {
            weekDates[i] = fmt.format(cal.getTime());
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
    }

    private void syncWeekToAppointments() {
        buildWeekDates(Calendar.getInstance());
        if (allAppointments.isEmpty()) return;
        for (String d : weekDates) {
            if (countForDate(d) > 0) return;
        }
        String firstDate = allAppointments.get(0).getAppointmentDate();
        if (firstDate != null && firstDate.length() >= 10) {
            try {
                Calendar cal = Calendar.getInstance();
                cal.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(firstDate.substring(0, 10)));
                buildWeekDates(cal);
            } catch (Exception ignored) {}
        }
    }

    private int countForDate(String date) {
        int count = 0;
        for (AppointmentResponse appt : allAppointments) {
            if (appt.getAppointmentDate() != null && appt.getAppointmentDate().startsWith(date)) {
                count++;
            }
        }
        return count;
    }

    private void updateToggleStyle(boolean isDay) {
        if (btnToggleDay == null || btnToggleWeek == null) return;
        btnToggleDay.setBackgroundResource(isDay ? R.drawable.bg_pill_dark : 0);
        btnToggleDay.setTextColor(getResources().getColor(isDay ? R.color.bg_white : R.color.primary_navy, null));
        btnToggleWeek.setBackgroundResource(isDay ? 0 : R.drawable.bg_pill_dark);
        btnToggleWeek.setTextColor(getResources().getColor(isDay ? R.color.primary_navy : R.color.bg_white, null));
    }

    private void updateKpiCounts() {
        int pending = 0;
        for (AppointmentResponse a : allAppointments) {
            if ("PENDING".equalsIgnoreCase(a.getStatus())) pending++;
        }
        if (tvKpiViewing != null) tvKpiViewing.setText(String.format(Locale.US, "%02d", allAppointments.size()));
        if (tvKpiHold != null) tvKpiHold.setText(String.format(Locale.US, "%02d", pending));
    }

    private void applyDateFilter() {
        updateKpiCounts();
        if (selectedDayIndex < 0 || selectedDayIndex >= weekDates.length) {
            adapter.setItems(allAppointments);
            showEmpty(allAppointments.isEmpty());
            return;
        }
        String targetDate = weekDates[selectedDayIndex];
        List<AppointmentResponse> filtered = new ArrayList<>();
        for (AppointmentResponse appt : allAppointments) {
            if (appt.getAppointmentDate() != null && appt.getAppointmentDate().startsWith(targetDate)) {
                filtered.add(appt);
            }
        }
        adapter.setItems(filtered);
        showEmpty(filtered.isEmpty());
    }

    private void renderWeekStrip() {
        for (int i = 0; i < dayLayouts.length; i++) {
            LinearLayout dayLayout = dayLayouts[i];
            if (dayLayout == null) continue;
            boolean isSelected = (i == selectedDayIndex);
            TextView tv1 = (TextView) dayLayout.getChildAt(0);
            TextView tv2 = (TextView) dayLayout.getChildAt(1);
            TextView tv3 = (TextView) dayLayout.getChildAt(2);

            if (tv1 != null) tv1.setText(dayLabels[i]);
            if (tv2 != null && weekDates[i] != null && weekDates[i].length() >= 10) {
                tv2.setText(weekDates[i].substring(8, 10));
            }
            if (tv3 != null && weekDates[i] != null) {
                int c = countForDate(weekDates[i]);
                tv3.setText(c > 0 ? c + " lịch" : "-");
            }

            if (isSelected) {
                dayLayout.setBackgroundResource(R.drawable.bg_landlord_btn_primary);
                if (tv1 != null) tv1.setTextColor(Color.parseColor("#CBD5E1"));
                if (tv2 != null) tv2.setTextColor(Color.WHITE);
                if (tv3 != null) tv3.setTextColor(Color.parseColor("#FDE047"));
            } else {
                dayLayout.setBackgroundResource(R.drawable.bg_landlord_day_card);
                if (tv1 != null) tv1.setTextColor(getResources().getColor(R.color.landlord_text_muted, null));
                if (tv2 != null) tv2.setTextColor(getResources().getColor(R.color.primary_navy, null));
                if (tv3 != null) tv3.setTextColor(getResources().getColor(R.color.landlord_text_muted, null));
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (activeAppointmentsCall != null) {
            activeAppointmentsCall.cancel();
            activeAppointmentsCall = null;
        }
        dayLayouts = null;
        progressAppointments = null;
        layoutEmptyAppts = null;
        tvKpiViewing = null;
        tvKpiHold = null;
        btnToggleDay = null;
        btnToggleWeek = null;
        if (rvAppointments != null) rvAppointments.setAdapter(null);
        rvAppointments = null;
        adapter = null;
    }
}
