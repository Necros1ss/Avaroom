package com.avaroom.app.ui.landlord;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.utils.TokenManager;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LandlordChatFragment extends Fragment {

    private long conversationId = -1L;
    private LandlordMessageAdapter adapter;
    private RecyclerView rvMessages;
    private EditText etMsg;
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
        return inflater.inflate(R.layout.fragment_landlord_chat, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        View btnBack = view.findViewById(R.id.btn_back_landlord_chat);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        }

        TextView tvPartner = view.findViewById(R.id.tv_chat_partner_name);
        TextView tvRoom = view.findViewById(R.id.tv_chat_room_info);
        if (getArguments() != null) {
            conversationId = getArguments().getLong("conversation_id", -1L);
            if (tvPartner != null) tvPartner.setText(getArguments().getString("partner_name", "Sinh viên"));
            if (tvRoom != null) tvRoom.setText(getArguments().getString("room_title", ""));
        }

        rvMessages = view.findViewById(R.id.rv_landlord_messages);
        etMsg = view.findViewById(R.id.et_landlord_msg);
        View btnSend = view.findViewById(R.id.btn_send_landlord_chat);

        adapter = new LandlordMessageAdapter();
        LinearLayoutManager lm = new LinearLayoutManager(requireContext());
        lm.setStackFromEnd(true);
        rvMessages.setLayoutManager(lm);
        rvMessages.setAdapter(adapter);

        if (btnSend != null) {
            btnSend.setOnClickListener(v -> sendMessage());
        }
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
                        if (!isAdded()) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            Object raw = response.body().getData().get("messages");
                            if (raw instanceof List) {
                                List<Map<String, Object>> list = (List<Map<String, Object>>) raw;
                                adapter.setItems(list);
                                if (scrollToBottom && !list.isEmpty()) {
                                    rvMessages.scrollToPosition(list.size() - 1);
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
        if (token == null || conversationId <= 0 || etMsg == null) return;

        String text = etMsg.getText().toString().trim();
        if (text.isEmpty()) return;

        RetrofitClient.getApiService().sendMessage(token, conversationId, Collections.singletonMap("content", text))
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded()) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            etMsg.setText("");
                            adapter.addItem(response.body().getData());
                            rvMessages.scrollToPosition(adapter.getItemCount() - 1);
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
}
