package com.avaroom.app.ui.landlord;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentStatsBinding;
import com.avaroom.app.utils.TokenManager;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class StatsFragment extends Fragment {

    private FragmentStatsBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentStatsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnBackStats.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        setupTabs();
        loadStats("month");
    }

    private void loadStats(String period) {
        String token = TokenManager.getToken(requireContext());
        if (token == null) return;

        RetrofitClient.getApiService().getLandlordStats(token, period).enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                   @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                if (!isAdded() || binding == null) return;
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                        && response.body().getData() != null) {
                    Map<String, Object> d = response.body().getData();
                    int totalRooms = asInt(d.get("total_rooms"));
                    int totalViews = asInt(d.get("total_views"));
                    int pending = asInt(d.get("pending_appointments"));
                    int confirmed = asInt(d.get("confirmed_appointments"));
                    int completed = asInt(d.get("completed_appointments"));

                    binding.tvStat1Value.setText(String.valueOf(totalRooms));
                    binding.tvStat1Desc.setText("Tổng lượt xem: " + totalViews + " • Hoàn thành: " + completed);
                    binding.tvStat2Value.setText(String.valueOf(pending));
                    binding.tvStat2Desc.setText("Đã xác nhận: " + confirmed + " • Hoàn thành: " + completed);
                } else {
                    Toast.makeText(requireContext(), "Không thể tải thống kê (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                if (!isAdded() || binding == null) return;
                Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private int asInt(Object val) {
        return val instanceof Number ? ((Number) val).intValue() : 0;
    }

    private void setupTabs() {
        binding.tabMonth.setOnClickListener(v -> { selectTab(binding.tabMonth); loadStats("month"); });
        binding.tabWeek.setOnClickListener(v -> { selectTab(binding.tabWeek); loadStats("week"); });
        binding.tabQuarter.setOnClickListener(v -> { selectTab(binding.tabQuarter); loadStats("quarter"); });
        binding.tabYear.setOnClickListener(v -> { selectTab(binding.tabYear); loadStats("year"); });
    }

    private void selectTab(TextView selectedTab) {
        TextView[] tabs = {binding.tabMonth, binding.tabWeek, binding.tabQuarter, binding.tabYear};
        for (TextView tab : tabs) {
            boolean active = tab == selectedTab;
            tab.setBackgroundResource(active ? R.drawable.bg_button_primary : R.drawable.bg_chip_pill);
            tab.setTextColor(getResources().getColor(active ? R.color.bg_white : R.color.text_secondary, null));
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
