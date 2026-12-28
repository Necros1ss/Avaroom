package com.avaroom.app.utils;

import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.ChatSocketManager;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.ui.landlord.LandlordConversationAdapter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Bộ điều phối danh sách hội thoại thời gian thực dùng chung cho Sinh viên và Chủ trọ.
 */
public final class ChatListHelper {

    private static final long FALLBACK_POLL_MS = 5000L;
    private static final long REFRESH_DEBOUNCE_MS = 400L;

    private final Fragment fragment;
    private final LandlordConversationAdapter adapter;
    @Nullable private final View progressView;
    @Nullable private final View emptyView;
    private final List<Map<String, Object>> allConversations = new ArrayList<>();
    private final Handler fallbackHandler = new Handler(Looper.getMainLooper());

    private String searchQuery = "";
    private boolean isActive = false;

    private boolean isViewActive() {
        return isActive && fragment.isAdded() && fragment.getView() != null;
    }

    private final Runnable debouncedRefreshRunnable = () -> {
        if (isViewActive()) fetchConversations(false);
    };

    private void scheduleDebouncedRefresh() {
        fallbackHandler.removeCallbacks(debouncedRefreshRunnable);
        fallbackHandler.postDelayed(debouncedRefreshRunnable, REFRESH_DEBOUNCE_MS);
    }

    private final Runnable fallbackPollRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isViewActive()) return;
            if (!ChatSocketManager.getInstance().isConnected()) {
                ChatSocketManager.getInstance().ensureConnected(fragment.requireContext());
                fetchConversations(false);
            }
            fallbackHandler.postDelayed(this, FALLBACK_POLL_MS);
        }
    };

    private final ChatSocketManager.Listener socketListener = new ChatSocketManager.Listener() {
        @Override
        public void onConnected() {
            if (isViewActive()) scheduleDebouncedRefresh();
        }

        @Override
        public void onNewMessage(@NonNull Map<String, Object> message) {
            if (!isViewActive()) return;
            long convId = RoomActionHelper.parseLongId(message.get("conversation_id"));
            long myId = TokenManager.getUserId(fragment.requireContext());
            boolean updated = applyRealtimeToAllConversations(convId, message, myId);
            if (!updated) scheduleDebouncedRefresh();
        }

        @Override
        public void onConversationUpdated(long conversationId, @Nullable Map<String, Object> lastMessage) {
            if (!isViewActive()) return;
            long myId = TokenManager.getUserId(fragment.requireContext());
            applyRealtimeToAllConversations(conversationId, lastMessage, myId);
            scheduleDebouncedRefresh();
        }

        @Override
        public void onMessagesDelivered(long conversationId, long deliveredBy) {
            if (!isViewActive()) return;
            adapter.updateConversationStatus(conversationId, true, false);
        }

        @Override
        public void onMessagesRead(long conversationId, long readBy) {
            if (!isViewActive()) return;
            adapter.updateConversationStatus(conversationId, true, true);
            scheduleDebouncedRefresh();
        }
    };

    public ChatListHelper(@NonNull Fragment fragment,
                          @NonNull LandlordConversationAdapter adapter,
                          @Nullable View progressView,
                          @Nullable View emptyView) {
        this.fragment = fragment;
        this.adapter = adapter;
        this.progressView = progressView;
        this.emptyView = emptyView;
    }

    public void onResume() {
        if (!fragment.isAdded()) return;
        isActive = true;
        ChatSocketManager.getInstance().ensureConnected(fragment.requireContext());
        ChatSocketManager.getInstance().addListener(socketListener);
        fetchConversations(allConversations.isEmpty());
        fallbackHandler.postDelayed(fallbackPollRunnable, FALLBACK_POLL_MS);
    }

    public void onPause() {
        isActive = false;
        fallbackHandler.removeCallbacks(fallbackPollRunnable);
        fallbackHandler.removeCallbacks(debouncedRefreshRunnable);
        ChatSocketManager.getInstance().removeListener(socketListener);
    }

    public void onDestroyView() {
        isActive = false;
        fallbackHandler.removeCallbacks(fallbackPollRunnable);
        fallbackHandler.removeCallbacks(debouncedRefreshRunnable);
        ChatSocketManager.getInstance().removeListener(socketListener);
    }

    public void setSearchQuery(@Nullable String query) {
        searchQuery = query != null ? query.trim().toLowerCase() : "";
        applyFilter();
    }

    public void fetchConversations(boolean showSpinner) {
        if (!fragment.isAdded() || fragment.getView() == null) return;
        String token = TokenManager.getToken(fragment.requireContext());
        if (token == null) return;

        if (showSpinner && progressView != null) {
            progressView.setVisibility(View.VISIBLE);
        }

        RetrofitClient.getApiService().getConversations(token, 1, 50)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    @SuppressWarnings("unchecked")
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isViewActive()) return;
                        if (progressView != null) progressView.setVisibility(View.GONE);
                        if (response.isSuccessful() && response.body() != null
                                && response.body().isSuccess() && response.body().getData() != null) {
                            Object raw = response.body().getData().get("conversations");
                            allConversations.clear();
                            if (raw instanceof List) {
                                allConversations.addAll((List<Map<String, Object>>) raw);
                            }
                            applyFilter();
                        } else if (showSpinner) {
                            Toast.makeText(fragment.requireContext(),
                                    "Không thể tải hội thoại (" + response.code() + ")",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!isViewActive()) return;
                        if (progressView != null) progressView.setVisibility(View.GONE);
                        if (showSpinner) {
                            Toast.makeText(fragment.requireContext(),
                                    "Lỗi kết nối: " + t.getMessage(),
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    @SuppressWarnings("unchecked")
    private boolean applyRealtimeToAllConversations(long conversationId,
                                                    @Nullable Map<String, Object> lastMessage,
                                                    long currentUserId) {
        if (conversationId <= 0 || lastMessage == null) return false;
        int foundIdx = -1;
        for (int i = 0; i < allConversations.size(); i++) {
            if (RoomActionHelper.parseLongId(allConversations.get(i).get("id")) == conversationId) {
                foundIdx = i;
                break;
            }
        }
        if (foundIdx < 0) return false;

        Map<String, Object> conv = allConversations.get(foundIdx);
        long newMsgId = RoomActionHelper.parseLongId(lastMessage.get("id"));
        boolean isDuplicate = false;
        Object rawPrev = conv.get("last_message");
        if (rawPrev instanceof Map) {
            Map<String, Object> prevMsg = (Map<String, Object>) rawPrev;
            long prevMsgId = RoomActionHelper.parseLongId(prevMsg.get("id"));
            if (newMsgId > 0 && prevMsgId > 0) {
                isDuplicate = (newMsgId == prevMsgId);
            } else {
                Object prevAt = prevMsg.get("created_at");
                Object newAt = lastMessage.get("created_at");
                Object prevContent = prevMsg.get("content");
                Object newContent = lastMessage.get("content");
                isDuplicate = prevAt != null && prevAt.equals(newAt)
                        && prevContent != null && prevContent.equals(newContent);
            }
        }

        conv.put("last_message", lastMessage);
        Object createdAt = lastMessage.get("created_at");
        if (createdAt != null) {
            conv.put("last_message_at", createdAt);
        }
        long senderId = RoomActionHelper.parseLongId(lastMessage.get("sender_id"));
        if (!isDuplicate && currentUserId > 0 && senderId > 0 && senderId != currentUserId) {
            int unread = RoomActionHelper.parseIntValue(conv.get("unread_count"));
            conv.put("unread_count", unread + 1);
        }

        if (foundIdx > 0) {
            allConversations.remove(foundIdx);
            allConversations.add(0, conv);
        }
        applyFilter();
        return true;
    }

    @SuppressWarnings("unchecked")
    private void applyFilter() {
        if (!fragment.isAdded() || fragment.getView() == null) return;
        if (searchQuery.isEmpty()) {
            adapter.setItems(allConversations);
            if (emptyView != null) {
                emptyView.setVisibility(allConversations.isEmpty() ? View.VISIBLE : View.GONE);
            }
            return;
        }
        List<Map<String, Object>> filtered = new ArrayList<>();
        for (Map<String, Object> conv : allConversations) {
            Map<String, Object> partner = conv.get("partner") instanceof Map ? (Map<String, Object>) conv.get("partner") : null;
            Map<String, Object> room = conv.get("room") instanceof Map ? (Map<String, Object>) conv.get("room") : null;
            String name = partner != null && partner.get("full_name") != null
                    ? String.valueOf(partner.get("full_name")).toLowerCase() : "";
            String roomTitle = room != null && room.get("title") != null
                    ? String.valueOf(room.get("title")).toLowerCase() : "";
            if (name.contains(searchQuery) || roomTitle.contains(searchQuery)) filtered.add(conv);
        }
        adapter.setItems(filtered);
        if (emptyView != null) {
            emptyView.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }
}
