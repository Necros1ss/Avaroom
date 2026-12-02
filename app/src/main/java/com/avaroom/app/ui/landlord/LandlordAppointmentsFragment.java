package com.avaroom.app.ui.landlord;

import android.app.AlertDialog;
import android.graphics.Color;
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
    private RecyclerView rvAppointments;
    private LandlordAppointmentAdapter adapter;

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
        RetrofitClient.getApiService().getLandlordAppointments(token).enqueue(new Callback<ApiResponse<List<AppointmentResponse>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<AppointmentResponse>>> call,
                                   @NonNull Response<ApiResponse<List<AppointmentResponse>>> response) {
                if (!isAdded()) return;
                showLoading(false);
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    allAppointments.clear();
                    List<AppointmentResponse> data = response.body().getData();
                    if (data != null) allAppointments.addAll(data);
                    syncWeekToAppointments();
                    renderWeekStrip();
                    applyDateFilter();
                } else {
                    showEmpty(adapter.getItemCount() == 0);
                    Toast.makeText(requireContext(), "Không thể tải lịch hẹn (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<AppointmentResponse>>> call, @NonNull Throwable t) {
                if (!isAdded()) return;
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

    private void applyDateFilter() {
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
                dayLayout.setBackgroundResource(R.drawable.bg_button_primary);
                if (tv1 != null) tv1.setTextColor(Color.parseColor("#CBD5E1"));
                if (tv2 != null) tv2.setTextColor(Color.WHITE);
                if (tv3 != null) tv3.setTextColor(Color.parseColor("#FDE047"));
            } else {
                dayLayout.setBackgroundResource(R.drawable.bg_chip_pill);
                if (tv1 != null) tv1.setTextColor(getResources().getColor(R.color.text_muted, null));
                if (tv2 != null) tv2.setTextColor(getResources().getColor(R.color.primary_black, null));
                if (tv3 != null) tv3.setTextColor(getResources().getColor(R.color.text_muted, null));
            }
        }
    }
}
