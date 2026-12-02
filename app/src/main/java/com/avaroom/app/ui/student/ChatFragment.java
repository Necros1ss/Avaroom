package com.avaroom.app.ui.student;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import com.avaroom.app.databinding.FragmentChatBinding;
import com.avaroom.app.ui.landlord.LandlordMessageAdapter;
import com.avaroom.app.utils.TokenManager;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChatFragment extends Fragment {

    private FragmentChatBinding binding;
    private long conversationId = -1L;
    private LandlordMessageAdapter adapter;
    private final Handler pollHandler = new Handler(Looper.getMainLooper());
    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            fetchMessages(false);
            pollHandler.postDelayed(this, 4000);
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentChatBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnBackChat.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        if (getArguments() != null) {
            conversationId = getArguments().getLong("conversation_id", -1L);
            String partnerName = getArguments().getString("partner_name", "Chủ trọ");
            String roomTitle = getArguments().getString("room_title", "");
            binding.tvChatPartnerName.setText(partnerName);
            binding.tvChatRoomInfo.setText(roomTitle.isEmpty() ? "AVAROOM" : roomTitle);
            binding.etChatInput.setHint("Nhập tin nhắn cho " + partnerName + "...");
        }

        adapter = new LandlordMessageAdapter();
        LinearLayoutManager lm = new LinearLayoutManager(requireContext());
        lm.setStackFromEnd(true);
        binding.rvMessages.setLayoutManager(lm);
        binding.rvMessages.setAdapter(adapter);

        binding.btnSendChat.setOnClickListener(v -> sendMessage());
    }

    @Override
    public void onResume() {
        super.onResume();
        if (conversationId > 0) {
            fetchMessages(true);
            markRead();
            // shortcut: HTTP polling instead of Socket.IO client dependency, upgrade to socket.io-client if real-time push is required
            pollHandler.postDelayed(pollRunnable, 4000);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        pollHandler.removeCallbacks(pollRunnable);
    }

    private void fetchMessages(boolean scrollToBottom) {
        String token = TokenManager.getToken(requireContext());
        if (token == null || conversationId <= 0) return;

        RetrofitClient.getApiService().getMessages(token, conversationId, 1, 50)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    @SuppressWarnings("unchecked")
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded() || binding == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            Object raw = response.body().getData().get("messages");
                            if (raw instanceof List) {
                                List<Map<String, Object>> list = (List<Map<String, Object>>) raw;
                                adapter.setItems(list);
                                if (scrollToBottom && !list.isEmpty()) {
                                    binding.rvMessages.scrollToPosition(list.size() - 1);
                                }
                            }
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {}
                });
    }

    private void markRead() {
        String token = TokenManager.getToken(requireContext());
        if (token == null || conversationId <= 0) return;
        RetrofitClient.getApiService().markMessagesAsRead(token, conversationId)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> c, @NonNull Response<ApiResponse<Map<String, Object>>> r) {}
                    @Override public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> c, @NonNull Throwable t) {}
                });
    }

    private void sendMessage() {
        String token = TokenManager.getToken(requireContext());
        if (token == null || conversationId <= 0 || binding == null) return;

        String text = binding.etChatInput.getText().toString().trim();
        if (text.isEmpty()) return;

        RetrofitClient.getApiService().sendMessage(token, conversationId, Collections.singletonMap("content", text))
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded() || binding == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            binding.etChatInput.setText("");
                            adapter.addItem(response.body().getData());
                            binding.rvMessages.scrollToPosition(adapter.getItemCount() - 1);
                        } else {
                            Toast.makeText(requireContext(), "Gửi tin nhắn thất bại (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
