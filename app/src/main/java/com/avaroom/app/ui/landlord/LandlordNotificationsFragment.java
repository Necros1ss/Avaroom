package com.avaroom.app.ui.landlord;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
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
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.utils.NotificationAdapter;
import com.avaroom.app.utils.RoomActionHelper;
import com.avaroom.app.utils.TokenManager;

import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LandlordNotificationsFragment extends Fragment {

    private NotificationAdapter adapter;
    private ProgressBar progressBar;
    private TextView tvEmpty;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_landlord_notifications, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        View btnBack = view.findViewById(R.id.btn_back_landlord_notif);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        }

        View btnMarkAll = view.findViewById(R.id.btn_mark_all_read_landlord);
        if (btnMarkAll != null) {
            btnMarkAll.setOnClickListener(v -> markAllRead());
        }

        progressBar = view.findViewById(R.id.progress_landlord_notif);
        tvEmpty = view.findViewById(R.id.tv_empty_landlord_notif);
        RecyclerView rv = view.findViewById(R.id.rv_landlord_notifications);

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

        if (rv != null) {
            rv.setLayoutManager(new LinearLayoutManager(requireContext()));
            rv.setAdapter(adapter);
        }

        loadNotifications();
    }

    @SuppressWarnings("unchecked")
    private void loadNotifications() {
        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) return;

        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
        if (tvEmpty != null) tvEmpty.setVisibility(View.GONE);

        RetrofitClient.getApiService().getNotifications(token, 1, 30)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded() || getView() == null) return;
                        if (progressBar != null) progressBar.setVisibility(View.GONE);
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            Object raw = response.body().getData().get("notifications");
                            List<Map<String, Object>> list = raw instanceof List ? (List<Map<String, Object>>) raw : null;
                            adapter.setItems(list);
                            if (tvEmpty != null) {
                                tvEmpty.setVisibility((list == null || list.isEmpty()) ? View.VISIBLE : View.GONE);
                            }
                        } else if (tvEmpty != null) {
                            tvEmpty.setVisibility(View.VISIBLE);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!isAdded() || getView() == null) return;
                        if (progressBar != null) progressBar.setVisibility(View.GONE);
                        if (tvEmpty != null) tvEmpty.setVisibility(View.VISIBLE);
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
                        if (!isAdded() || getView() == null) return;
                        if (response.isSuccessful()) {
                            Toast.makeText(requireContext(), "Đã đánh dấu tất cả là đã đọc", Toast.LENGTH_SHORT).show();
                            loadNotifications();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Object>> call, @NonNull Throwable t) {}
                });
    }
}
