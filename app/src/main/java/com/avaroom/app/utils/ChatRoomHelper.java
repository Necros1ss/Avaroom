package com.avaroom.app.utils;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;

import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.ChatSocketManager;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.ui.landlord.LandlordMessageAdapter;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.UUID;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Bộ điều phối phiên chat thời gian thực dùng chung cho Sinh viên và Chủ trọ:
 * - Tham gia/rời room Socket.IO
 * - Tải lịch sử tin nhắn + đồng bộ dự phòng khi socket gián đoạn
 * - Gửi tin lạc quan ("Đang gửi..." -> "Đã gửi" -> "Đã nhận" -> "Đã xem")
 * - Tự động đánh dấu "Đã xem" ngay khi tin mới từ đối phương tới lúc màn hình đang mở
 */
public final class ChatRoomHelper {

    private static final long FALLBACK_POLL_MS = 8000L;

    private final Fragment fragment;
    private final long conversationId;
    private final RecyclerView recyclerView;
    private final LandlordMessageAdapter adapter;
    private final EditText inputView;
    private final Handler fallbackHandler = new Handler(Looper.getMainLooper());

    private boolean isActive = false;
    private boolean isSending = false;
    private String partnerPhone = "";

    private boolean isViewActive() {
        return isActive && fragment.isAdded() && fragment.getView() != null;
    }

    private final Runnable fallbackPollRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isViewActive()) return;
            if (!ChatSocketManager.getInstance().isConnected()) {
                ChatSocketManager.getInstance().ensureConnected(fragment.requireContext());
                fetchMessages(false);
            }
            fallbackHandler.postDelayed(this, FALLBACK_POLL_MS);
        }
    };

    private final ChatSocketManager.Listener socketListener = new ChatSocketManager.Listener() {
        @Override
        public void onConnected() {
            if (!isViewActive()) return;
            ChatSocketManager.getInstance().joinConversation(conversationId);
            fetchMessages(false);
            ChatSocketManager.getInstance().markRead(conversationId);
        }

        @Override
        public void onNewMessage(@NonNull Map<String, Object> message) {
            if (!isViewActive()) return;
            long msgConvId = RoomActionHelper.parseLongId(message.get("conversation_id"));
            if (msgConvId != conversationId) return;

            boolean inserted = adapter.upsertMessage(message);
            if (inserted && adapter.getItemCount() > 0) {
                recyclerView.scrollToPosition(adapter.getItemCount() - 1);
            }
            if (!Boolean.TRUE.equals(message.get("is_mine"))) {
                ChatSocketManager.getInstance().markRead(conversationId);
            }
        }

        @Override
        public void onMessagesDelivered(long convId, long deliveredBy) {
            if (!isViewActive() || convId != conversationId) return;
            if (deliveredBy != TokenManager.getUserId(fragment.requireContext())) {
                adapter.markOutgoingDelivered();
            }
        }

        @Override
        public void onMessagesRead(long convId, long readBy) {
            if (!isViewActive() || convId != conversationId) return;
            if (readBy != TokenManager.getUserId(fragment.requireContext())) {
                adapter.markOutgoingRead();
            }
        }
    };

    public ChatRoomHelper(@NonNull Fragment fragment,
                          long conversationId,
                          @NonNull RecyclerView recyclerView,
                          @NonNull LandlordMessageAdapter adapter,
                          @NonNull EditText inputView) {
        this.fragment = fragment;
        this.conversationId = conversationId;
        this.recyclerView = recyclerView;
        this.adapter = adapter;
        this.inputView = inputView;

        this.inputView.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendMessage();
                return true;
            }
            return false;
        });
    }

    public void onResume() {
        if (conversationId <= 0 || !fragment.isAdded()) return;
        isActive = true;
        ChatSocketManager socketManager = ChatSocketManager.getInstance();
        socketManager.addListener(socketListener);
        socketManager.ensureConnected(fragment.requireContext());
        socketManager.joinConversation(conversationId);

        fetchMessages(true);
        markReadRestAndSocket();
        fallbackHandler.postDelayed(fallbackPollRunnable, FALLBACK_POLL_MS);
    }

    public void onPause() {
        isActive = false;
        fallbackHandler.removeCallbacks(fallbackPollRunnable);
        ChatSocketManager socketManager = ChatSocketManager.getInstance();
        socketManager.removeListener(socketListener);
        if (conversationId > 0) {
            socketManager.leaveConversation(conversationId);
        }
    }

    public void bindCallButton(@Nullable View callButton, @Nullable String initialPhone) {
        partnerPhone = initialPhone != null ? initialPhone.trim() : "";
        if (partnerPhone.isEmpty() && conversationId > 0 && fragment.isAdded()) {
            String token = TokenManager.getToken(fragment.requireContext());
            if (token != null && !token.isEmpty()) {
                RetrofitClient.getApiService().getConversationDetail(token, conversationId)
                        .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                            @Override
                            public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                                   @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                                if (!fragment.isAdded() || fragment.getView() == null) return;
                                if (response.isSuccessful() && response.body() != null
                                        && response.body().getData() != null) {
                                    Object p = response.body().getData().get("partner");
                                    if (p instanceof Map && ((Map<?, ?>) p).get("phone_number") != null) {
                                        partnerPhone = String.valueOf(((Map<?, ?>) p).get("phone_number")).trim();
                                    }
                                }
                            }

                            @Override
                            public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {}
                        });
            }
        }
        if (callButton != null) {
            callButton.setOnClickListener(v -> {
                if (!fragment.isAdded()) return;
                String phone = partnerPhone != null ? partnerPhone.trim() : "";
                if (phone.isEmpty()) {
                    Toast.makeText(fragment.requireContext(), "Người dùng chưa cập nhật số điện thoại", Toast.LENGTH_SHORT).show();
                    return;
                }
                try {
                    fragment.startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone)));
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(fragment.requireContext(), "Thiết bị không hỗ trợ gọi điện", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    public void onDestroyView() {
        isActive = false;
        isSending = false;
        fallbackHandler.removeCallbacks(fallbackPollRunnable);
        ChatSocketManager.getInstance().removeListener(socketListener);
    }

    public void sendMessage() {
        if (isSending || conversationId <= 0 || !isViewActive()) return;
        String text = inputView.getText().toString().trim();
        if (text.isEmpty()) return;

        isSending = true;
        inputView.setText("");

        String tempId = UUID.randomUUID().toString();
        Map<String, Object> optimistic = new HashMap<>();
        optimistic.put("temp_id", tempId);
        optimistic.put("conversation_id", conversationId);
        optimistic.put("content", text);
        optimistic.put("is_mine", Boolean.TRUE);
        optimistic.put("is_delivered", Boolean.FALSE);
        optimistic.put("is_read", Boolean.FALSE);
        optimistic.put("client_status", "SENDING");
        optimistic.put("created_at", currentIsoUtc());

        adapter.addItem(optimistic);
        recyclerView.scrollToPosition(adapter.getItemCount() - 1);

        ChatSocketManager.getInstance().sendMessage(conversationId, text, (serverMsg, errorMsg) -> {
            isSending = false;
            if (!fragment.isAdded() || fragment.getView() == null) return;
            if (serverMsg != null) {
                serverMsg.put("is_mine", Boolean.TRUE);
                adapter.replaceTempMessage(tempId, serverMsg);
                if (adapter.getItemCount() > 0) {
                    recyclerView.scrollToPosition(adapter.getItemCount() - 1);
                }
            } else {
                adapter.replaceTempMessage(tempId, null);
                inputView.setText(text);
                inputView.setSelection(text.length());
                Toast.makeText(fragment.requireContext(),
                        errorMsg != null ? errorMsg : "Gửi tin nhắn thất bại",
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void fetchMessages(boolean scrollToBottom) {
        if (!fragment.isAdded() || fragment.getView() == null) return;
        String token = TokenManager.getToken(fragment.requireContext());
        if (token == null || conversationId <= 0) return;

        RetrofitClient.getApiService().getMessages(token, conversationId, 1, 50)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isViewActive()) return;
                        if (response.isSuccessful() && response.body() != null
                                && response.body().isSuccess() && response.body().getData() != null) {
                            List<Map<String, Object>> list = RoomActionHelper.toChronologicalMessages(
                                    response.body().getData().get("messages"));
                            int prevCount = adapter.getItemCount();
                            adapter.setItems(list);
                            if (!list.isEmpty() && (scrollToBottom || list.size() > prevCount)) {
                                recyclerView.scrollToPosition(list.size() - 1);
                            }
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {}
                });
    }

    private void markReadRestAndSocket() {
        ChatSocketManager.getInstance().markRead(conversationId);
        if (!fragment.isAdded()) return;
        String token = TokenManager.getToken(fragment.requireContext());
        if (token == null || conversationId <= 0) return;
        RetrofitClient.getApiService().markMessagesAsRead(token, conversationId)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> c, @NonNull Response<ApiResponse<Map<String, Object>>> r) {}
                    @Override public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> c, @NonNull Throwable t) {}
                });
    }

    private static String currentIsoUtc() {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
        return fmt.format(new Date());
    }
}
