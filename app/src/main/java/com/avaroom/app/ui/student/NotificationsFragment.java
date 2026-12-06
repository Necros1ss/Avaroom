package com.avaroom.app.ui.student;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentNotificationsBinding;
import com.avaroom.app.utils.NotificationAdapter;
import com.avaroom.app.utils.RoomActionHelper;
import com.avaroom.app.utils.TokenManager;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class NotificationsFragment extends Fragment {

    private FragmentNotificationsBinding binding;
    private NotificationAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentNotificationsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnBackNotif.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        binding.btnMarkAllRead.setOnClickListener(v -> markAllRead());

        adapter = new NotificationAdapter(item -> {
            long id = RoomActionHelper.parseLongId(item.get("id"));
            if (id > 0 && !Boolean.TRUE.equals(item.get("is_read"))) {
                item.put("is_read", Boolean.TRUE);
                adapter.notifyDataSetChanged();
                String token = TokenManager.getToken(requireContext());
                if (token != null) {
                    RetrofitClient.getApiService().markNotificationRead(token, id)
                            .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                                @Override public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> c, @NonNull Response<ApiResponse<Map<String, Object>>> r) {}
                                @Override public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> c, @NonNull Throwable t) {}
                            });
                }
            }
        });
        binding.rvNotifications.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvNotifications.setAdapter(adapter);

        loadNotifications();
    }

    @SuppressWarnings("unchecked")
    private void loadNotifications() {
        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) return;

        binding.progressNotifications.setVisibility(View.VISIBLE);
        binding.tvEmptyNotifications.setVisibility(View.GONE);

        RetrofitClient.getApiService().getNotifications(token, 1, 30)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded() || binding == null) return;
                        binding.progressNotifications.setVisibility(View.GONE);
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            Object raw = response.body().getData().get("notifications");
                            List<Map<String, Object>> list = raw instanceof List ? (List<Map<String, Object>>) raw : null;
                            adapter.setItems(list);
                            binding.tvEmptyNotifications.setVisibility(
                                    (list == null || list.isEmpty()) ? View.VISIBLE : View.GONE);
                        } else {
                            binding.tvEmptyNotifications.setVisibility(View.VISIBLE);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        binding.progressNotifications.setVisibility(View.GONE);
                        binding.tvEmptyNotifications.setVisibility(View.VISIBLE);
                    }
                });
    }

    private void markAllRead() {
        String token = TokenManager.getToken(requireContext());
        if (token == null) return;
        RetrofitClient.getApiService().markAllNotificationsRead(token)
                .enqueue(new Callback<ApiResponse<Object>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Object>> call, @NonNull Response<ApiResponse<Object>> response) {
                        if (!isAdded() || binding == null) return;
                        if (response.isSuccessful()) {
                            Toast.makeText(requireContext(), "Đã đánh dấu tất cả là đã đọc", Toast.LENGTH_SHORT).show();
                            loadNotifications();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Object>> call, @NonNull Throwable t) {}
                });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
