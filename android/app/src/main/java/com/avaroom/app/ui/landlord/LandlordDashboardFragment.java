package com.avaroom.app.ui.landlord;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.RoomResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentLandlordDashboardBinding;
import com.avaroom.app.utils.TokenManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LandlordDashboardFragment extends Fragment {

    private FragmentLandlordDashboardBinding binding;
    private LandlordRoomAdapter roomAdapter;
    private final List<RoomResponse> allRooms = new ArrayList<>();
    private String currentFilter = "ALL";
    private String searchQuery = "";
    private boolean isLoading = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentLandlordDashboardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnCreatePost.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_dashboard_to_createPost));
        binding.btnDashboardNotifications.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_dashboard_to_notifications));

        setupRecyclerView();
        setupTabs();
        setupSearch();
    }

    @Override
    public void onResume() {
        super.onResume();
        fetchMyRooms();
        fetchDashboardStats();
        if (binding != null) {
            com.avaroom.app.utils.NotificationUiHelper.refreshUnreadBadge(
                    requireContext(), binding.tvNotifBadgeDashboard);
        }
    }

    private void setupSearch() {
        binding.etSearchDashboard.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s.toString().trim().toLowerCase();
                applyFilter();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void setupRecyclerView() {
        roomAdapter = new LandlordRoomAdapter(new LandlordRoomAdapter.OnRoomActionListener() {
            @Override
            public void onRoomClick(RoomResponse room) {
                if (getView() != null) {
                    Bundle args = new Bundle();
                    args.putLong("room_id", room.getId());
                    Navigation.findNavController(getView()).navigate(R.id.action_dashboard_to_postDetail, args);
                }
            }

            @Override
            public void onDeleteClick(RoomResponse room) {
                confirmDeleteRoom(room);
            }
        });
        binding.rvLandlordRooms.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvLandlordRooms.setAdapter(roomAdapter);
    }

    private void setupTabs() {
        binding.tabTatCa.setOnClickListener(v -> {
            currentFilter = "ALL";
            selectTab(binding.tabTatCa);
            applyFilter();
        });

        binding.tabConTrong.setOnClickListener(v -> {
            currentFilter = "AVAILABLE";
            selectTab(binding.tabConTrong);
            applyFilter();
        });

        binding.tabDaCoc.setOnClickListener(v -> {
            currentFilter = "RENTED";
            selectTab(binding.tabDaCoc);
            applyFilter();
        });

        binding.tabChoDuyet.setOnClickListener(v -> {
            currentFilter = "PENDING";
            selectTab(binding.tabChoDuyet);
            applyFilter();
        });
    }

    private void selectTab(TextView selectedTab) {
        binding.tabTatCa.setBackgroundResource(R.drawable.bg_chip_pill);
        binding.tabTatCa.setTextColor(getResources().getColor(R.color.text_primary, null));

        binding.tabConTrong.setBackgroundResource(R.drawable.bg_chip_pill);
        binding.tabConTrong.setTextColor(getResources().getColor(R.color.text_primary, null));

        binding.tabDaCoc.setBackgroundResource(R.drawable.bg_chip_pill);
        binding.tabDaCoc.setTextColor(getResources().getColor(R.color.text_primary, null));

        binding.tabChoDuyet.setBackgroundResource(R.drawable.bg_chip_pill);
        binding.tabChoDuyet.setTextColor(getResources().getColor(R.color.text_primary, null));

        selectedTab.setBackgroundResource(R.drawable.bg_button_primary);
        selectedTab.setTextColor(getResources().getColor(R.color.bg_white, null));
    }

    private void fetchMyRooms() {
        if (isLoading || binding == null) return;

        String token = TokenManager.getToken(requireContext());
        if (token == null) {
            showEmptyState(true);
            return;
        }

        isLoading = true;
        setLoadingState(true);

        RetrofitClient.getApiService().getMyRooms(token).enqueue(new Callback<ApiResponse<List<RoomResponse>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<List<RoomResponse>>> call,
                                   @NonNull Response<ApiResponse<List<RoomResponse>>> response) {
                isLoading = false;
                if (!isAdded() || binding == null) return;
                setLoadingState(false);

                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    allRooms.clear();
                    List<RoomResponse> data = response.body().getData();
                    if (data != null) {
                        allRooms.addAll(data);
                    }
                    updateRoomMetrics();
                    applyFilter();
                } else {
                    showEmptyState(allRooms.isEmpty());
                    Toast.makeText(requireContext(), "Không thể tải danh sách phòng (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<List<RoomResponse>>> call, @NonNull Throwable t) {
                isLoading = false;
                if (!isAdded() || binding == null) return;
                setLoadingState(false);
                showEmptyState(allRooms.isEmpty());
                Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void fetchDashboardStats() {
        String token = TokenManager.getToken(requireContext());
        if (token == null || binding == null) return;

        RetrofitClient.getApiService().getLandlordStats(token, null).enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                   @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                if (!isAdded() || binding == null) return;
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                        && response.body().getData() != null) {
                    Map<String, Object> d = response.body().getData();
                    int pending = d.get("pending_appointments") instanceof Number ? ((Number) d.get("pending_appointments")).intValue() : 0;
                    int confirmed = d.get("confirmed_appointments") instanceof Number ? ((Number) d.get("confirmed_appointments")).intValue() : 0;
                    binding.tvKpiAppointments.setText(String.valueOf(pending + confirmed));
                    binding.tvKpiPendingAppts.setText("Chờ duyệt: " + pending);
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {}
        });
    }

    private void updateRoomMetrics() {
        if (binding == null) return;
        int total = allRooms.size();
        int available = 0, rented = 0, pending = 0;
        Set<String> districts = new HashSet<>();

        for (RoomResponse room : allRooms) {
            String status = room.getStatus() != null ? room.getStatus().toUpperCase() : "";
            if ("AVAILABLE".equals(status)) available++;
            else if ("RENTED".equals(status)) rented++;
            else if ("PENDING".equals(status)) pending++;
            if (room.getDistrict() != null && !room.getDistrict().trim().isEmpty()) {
                districts.add(room.getDistrict().trim());
            }
        }

        binding.tvKpiTotalRooms.setText(String.valueOf(total));
        binding.tvKpiDistricts.setText(districts.size() + " khu vực");
        binding.tvKpiRentRatio.setText(rented + " / " + total);
        binding.tvKpiAvailable.setText("Trống " + available + " phòng");

        binding.tabTatCa.setText("Tất cả (" + total + ")");
        binding.tabConTrong.setText("Còn trống (" + available + ")");
        binding.tabDaCoc.setText("Đã cọc (" + rented + ")");
        binding.tabChoDuyet.setText("Chờ duyệt (" + pending + ")");
    }

    private void applyFilter() {
        if (binding == null) return;
        List<RoomResponse> filtered = new ArrayList<>();
        for (RoomResponse room : allRooms) {
            String status = room.getStatus() != null ? room.getStatus().toUpperCase() : "";
            boolean matchesTab = "ALL".equals(currentFilter) || currentFilter.equals(status);
            boolean matchesSearch = searchQuery.isEmpty()
                    || ("avr-" + room.getId()).contains(searchQuery)
                    || (room.getTitle() != null && room.getTitle().toLowerCase().contains(searchQuery))
                    || (room.getAddress() != null && room.getAddress().toLowerCase().contains(searchQuery))
                    || (room.getDistrict() != null && room.getDistrict().toLowerCase().contains(searchQuery));
            if (matchesTab && matchesSearch) {
                filtered.add(room);
            }
        }
        roomAdapter.setRooms(filtered);
        showEmptyState(filtered.isEmpty());
    }

    private void setLoadingState(boolean loading) {
        binding.progressLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (loading) {
            binding.rvLandlordRooms.setVisibility(View.GONE);
            binding.layoutEmptyDashboard.setVisibility(View.GONE);
        }
    }

    private void showEmptyState(boolean isEmpty) {
        binding.layoutEmptyDashboard.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        binding.rvLandlordRooms.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
    }

    private void confirmDeleteRoom(RoomResponse room) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Xác nhận xóa phòng")
                .setMessage("Bạn có chắc chắn muốn xóa tin đăng \"AVR-" + room.getId() + "\" không?")
                .setPositiveButton("Xóa", (dialog, which) -> deleteRoom(room))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void deleteRoom(RoomResponse room) {
        String token = TokenManager.getToken(requireContext());
        if (token == null) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập lại", Toast.LENGTH_SHORT).show();
            return;
        }

        RetrofitClient.getApiService().deleteRoom(token, room.getId()).enqueue(new Callback<ApiResponse<Object>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Object>> call,
                                   @NonNull Response<ApiResponse<Object>> response) {
                if (!isAdded() || binding == null) return;

                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    allRooms.removeIf(r -> r.getId() == room.getId());
                    roomAdapter.removeRoomById(room.getId());
                    updateRoomMetrics();
                    showEmptyState(roomAdapter.getItemCount() == 0);
                    Toast.makeText(requireContext(), "Đã xóa tin đăng #AVR-" + room.getId(), Toast.LENGTH_SHORT).show();
                } else {
                    String msg = (response.body() != null && response.body().getMessage() != null)
                            ? response.body().getMessage()
                            : "Xóa phòng thất bại (" + response.code() + ")";
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Object>> call, @NonNull Throwable t) {
                if (!isAdded() || binding == null) return;
                Toast.makeText(requireContext(), "Lỗi kết nối khi xóa: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
