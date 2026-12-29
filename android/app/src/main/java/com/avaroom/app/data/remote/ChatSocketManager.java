package com.avaroom.app.data.remote;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.avaroom.app.BuildConfig;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.utils.ImageCompressUtils;
import com.avaroom.app.utils.RoomActionHelper;
import com.avaroom.app.utils.TokenManager;

import org.json.JSONObject;

import java.net.URISyntaxException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.atomic.AtomicBoolean;

import io.socket.client.AckWithTimeout;
import io.socket.client.IO;
import io.socket.client.Socket;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Quản lý kết nối Socket.IO dùng chung cho cả Sinh viên và Chủ trọ:
 * - Gửi/nhận tin nhắn thời gian thực
 * - Cập nhật trạng thái Đã gửi / Đã nhận / Đã xem tức thì
 * - Tự động nối lại phòng chat hiện tại và fallback REST nếu mất kết nối socket
 */
public final class ChatSocketManager {

    private static final String TAG = "ChatSocketManager";
    private static final ChatSocketManager INSTANCE = new ChatSocketManager();

    public interface Listener {
        default void onConnected() {}
        default void onDisconnected() {}
        default void onNewMessage(@NonNull Map<String, Object> message) {}
        default void onMessagesDelivered(long conversationId, long deliveredBy) {}
        default void onMessagesRead(long conversationId, long readBy) {}
        default void onConversationUpdated(long conversationId) {}
        default void onConversationUpdated(long conversationId, @Nullable Map<String, Object> lastMessage) {
            onConversationUpdated(conversationId);
        }
    }

    public interface SendCallback {
        void onResult(@Nullable Map<String, Object> serverMessage, @Nullable String errorMessage);
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final CopyOnWriteArraySet<Listener> listeners = new CopyOnWriteArraySet<>();

    private Context appContext;
    private Socket socket;
    private String currentToken;
    private long currentUserId = -1L;
    private volatile long activeConversationId = -1L;
    private final AtomicBoolean isRefreshingToken = new AtomicBoolean(false);

    private ChatSocketManager() {}

    public static ChatSocketManager getInstance() {
        return INSTANCE;
    }

    public void addListener(@NonNull Listener listener) {
        listeners.add(listener);
    }

    public void removeListener(@NonNull Listener listener) {
        listeners.remove(listener);
    }

    /** Tạo listener dùng chung cho màn hình danh sách hội thoại / badge khi có cập nhật chat. */
    public static Listener createRefreshListener(@NonNull Runnable onUpdate) {
        return new Listener() {
            @Override public void onNewMessage(@NonNull Map<String, Object> message) { onUpdate.run(); }
            @Override public void onMessagesDelivered(long conversationId, long deliveredBy) { onUpdate.run(); }
            @Override public void onMessagesRead(long conversationId, long readBy) { onUpdate.run(); }
            @Override public void onConversationUpdated(long conversationId) { onUpdate.run(); }
        };
    }

    public boolean isConnected() {
        return socket != null && socket.connected();
    }

    /** Kết nối lại bằng JWT mới sau khi refresh token nếu socket đã từng được khởi tạo. */
    public synchronized void reconnectIfInitialized(@NonNull Context context) {
        if (socket != null) {
            ensureConnected(context);
        }
    }

    /** Đảm bảo Socket.IO đang kết nối bằng JWT của user hiện tại. */
    public synchronized void ensureConnected(@NonNull Context context) {
        appContext = context.getApplicationContext();
        String accessToken = TokenManager.getAccessToken(appContext);
        if (accessToken == null || accessToken.isEmpty()) {
            disconnect();
            return;
        }
        currentUserId = TokenManager.getUserId(appContext);

        if (socket != null && accessToken.equals(currentToken)) {
            if (!socket.connected()) {
                socket.connect();
            }
            return;
        }

        disconnectInternal();
        currentToken = accessToken;

        try {
            String baseUrl = BuildConfig.BASE_URL;
            if (baseUrl.endsWith("/")) {
                baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
            }

            IO.Options options = new IO.Options();
            options.auth = Collections.singletonMap("token", accessToken);
            options.transports = new String[]{"websocket", "polling"};
            options.forceNew = true;
            options.reconnection = true;
            options.reconnectionAttempts = 5;
            options.reconnectionDelay = 1000;
            options.reconnectionDelayMax = 5000;
            options.timeout = 15000;

            socket = IO.socket(baseUrl, options);
            bindSocketEvents(socket);
            socket.connect();
        } catch (URISyntaxException e) {
            Log.e(TAG, "Invalid socket URL", e);
        }
    }

    public synchronized void disconnect() {
        activeConversationId = -1L;
        currentToken = null;
        currentUserId = -1L;
        disconnectInternal();
    }

    private void disconnectInternal() {
        if (socket != null) {
            socket.off();
            socket.disconnect();
            socket.close();
            socket = null;
        }
    }

    public void joinConversation(long conversationId) {
        if (conversationId <= 0) return;
        activeConversationId = conversationId;
        if (appContext != null) {
            ensureConnected(appContext);
        }
        emitJoin(conversationId);
    }

    public void leaveConversation(long conversationId) {
        if (activeConversationId == conversationId) {
            activeConversationId = -1L;
        }
        if (socket != null && socket.connected() && conversationId > 0) {
            try {
                JSONObject payload = new JSONObject();
                payload.put("conversation_id", conversationId);
                socket.emit("leave_conversation", payload);
            } catch (Exception ignored) {}
        }
    }

    public void markDelivered(long conversationId) {
        if (socket != null && socket.connected() && conversationId > 0) {
            try {
                JSONObject payload = new JSONObject();
                payload.put("conversation_id", conversationId);
                socket.emit("mark_delivered", payload);
            } catch (Exception ignored) {}
        }
    }

    public void markRead(long conversationId) {
        if (conversationId <= 0) return;
        if (socket != null && socket.connected()) {
            try {
                JSONObject payload = new JSONObject();
                payload.put("conversation_id", conversationId);
                socket.emit("mark_read", payload);
                return;
            } catch (Exception ignored) {}
        }
        if (appContext != null) {
            String bearer = TokenManager.getToken(appContext);
            if (bearer != null) {
                RetrofitClient.getApiService().markMessagesAsRead(bearer, conversationId)
                        .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                            @Override public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> c, @NonNull Response<ApiResponse<Map<String, Object>>> r) {}
                            @Override public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> c, @NonNull Throwable t) {}
                        });
            }
        }
    }

    public void sendMessage(long conversationId, @NonNull String content, @NonNull SendCallback callback) {
        if (conversationId <= 0) {
            callback.onResult(null, "Cuộc hội thoại không hợp lệ");
            return;
        }
        if (socket != null && socket.connected()) {
            try {
                JSONObject payload = new JSONObject();
                payload.put("conversation_id", conversationId);
                payload.put("content", content);
                socket.emit("send_message", payload, new AckWithTimeout(8000) {
                    @Override
                    public void onSuccess(Object... args) {
                        JSONObject res = (args != null && args.length > 0 && args[0] instanceof JSONObject)
                                ? (JSONObject) args[0] : null;
                        if (res != null && res.optBoolean("success", false)) {
                            JSONObject data = res.optJSONObject("data");
                            Map<String, Object> msgMap = data != null ? jsonToMessageMap(data) : null;
                            mainHandler.post(() -> callback.onResult(msgMap, null));
                        } else {
                            String msg = res != null ? res.optString("message", "Gửi tin nhắn thất bại") : "Gửi tin nhắn thất bại";
                            mainHandler.post(() -> callback.onResult(null, msg));
                        }
                    }

                    @Override
                    public void onTimeout() {
                        sendMessageViaRest(conversationId, content, callback, null);
                    }
                });
                return;
            } catch (Exception e) {
                Log.w(TAG, "Socket send failed, falling back to REST", e);
            }
        }
        sendMessageViaRest(conversationId, content, callback, null);
    }

    private void sendMessageViaRest(long conversationId,
                                    @NonNull String content,
                                    @NonNull SendCallback callback,
                                    @Nullable String priorSocketErr) {
        if (appContext == null) {
            mainHandler.post(() -> callback.onResult(null, priorSocketErr != null && !priorSocketErr.isEmpty()
                    ? priorSocketErr : "Chưa khởi tạo kết nối"));
            return;
        }
        String bearer = TokenManager.getToken(appContext);
        if (bearer == null) {
            mainHandler.post(() -> callback.onResult(null, "Phiên đăng nhập đã hết hạn"));
            return;
        }
        RetrofitClient.getApiService().sendMessage(bearer, conversationId, Collections.singletonMap("content", content))
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (response.isSuccessful() && response.body() != null
                                && response.body().isSuccess() && response.body().getData() != null) {
                            callback.onResult(response.body().getData(), null);
                        } else {
                            callback.onResult(null, "Gửi tin nhắn thất bại (" + response.code() + ")");
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        callback.onResult(null, "Lỗi kết nối: " + t.getMessage());
                    }
                });
    }

    private void emitJoin(long conversationId) {
        if (socket != null && socket.connected() && conversationId > 0) {
            try {
                JSONObject payload = new JSONObject();
                payload.put("conversation_id", conversationId);
                socket.emit("join_conversation", payload);
            } catch (Exception ignored) {}
        }
    }

    private void bindSocketEvents(@NonNull Socket s) {
        s.on(Socket.EVENT_CONNECT, args -> {
            long activeId = activeConversationId;
            if (activeId > 0) {
                emitJoin(activeId);
            }
            mainHandler.post(() -> {
                for (Listener l : listeners) l.onConnected();
            });
        });

        s.on(Socket.EVENT_DISCONNECT, args -> mainHandler.post(() -> {
            for (Listener l : listeners) l.onDisconnected();
        }));

        s.on(Socket.EVENT_CONNECT_ERROR, args -> {
            if (appContext == null) return;
            String latest = TokenManager.getAccessToken(appContext);
            if (latest != null && !latest.isEmpty() && !latest.equals(currentToken)) {
                ensureConnected(appContext);
                return;
            }
            String errText = (args != null && args.length > 0 && args[0] != null) ? String.valueOf(args[0]) : "";
            boolean looksAuthError = errText.contains("TOKEN_EXPIRED")
                    || errText.contains("INVALID_TOKEN")
                    || errText.toLowerCase(java.util.Locale.US).contains("expired");
            if (looksAuthError && isRefreshingToken.compareAndSet(false, true)) {
                ImageCompressUtils.runAsync(() -> {
                    try {
                        String newToken = RetrofitClient.refreshTokensSynchronously();
                        if (newToken != null && !newToken.isEmpty() && appContext != null) {
                            ensureConnected(appContext);
                        }
                    } finally {
                        isRefreshingToken.set(false);
                    }
                });
            }
        });

        s.on("new_message", args -> {
            if (args == null || args.length == 0 || !(args[0] instanceof JSONObject)) return;
            Map<String, Object> msg = jsonToMessageMap((JSONObject) args[0]);
            long convId = RoomActionHelper.parseLongId(msg.get("conversation_id"));
            boolean isMine = Boolean.TRUE.equals(msg.get("is_mine"));
            if (!isMine && convId > 0 && convId != activeConversationId) {
                markDelivered(convId);
            }
            mainHandler.post(() -> {
                for (Listener l : listeners) l.onNewMessage(msg);
            });
        });

        s.on("messages_delivered", args -> {
            if (args == null || args.length == 0 || !(args[0] instanceof JSONObject)) return;
            JSONObject obj = (JSONObject) args[0];
            long convId = RoomActionHelper.parseLongId(obj.opt("conversation_id"));
            long deliveredBy = RoomActionHelper.parseLongId(obj.opt("delivered_by"));
            mainHandler.post(() -> {
                for (Listener l : listeners) l.onMessagesDelivered(convId, deliveredBy);
            });
        });

        s.on("messages_read", args -> {
            if (args == null || args.length == 0 || !(args[0] instanceof JSONObject)) return;
            JSONObject obj = (JSONObject) args[0];
            long convId = RoomActionHelper.parseLongId(obj.opt("conversation_id"));
            long readBy = RoomActionHelper.parseLongId(obj.opt("read_by"));
            mainHandler.post(() -> {
                for (Listener l : listeners) l.onMessagesRead(convId, readBy);
            });
        });

        s.on("conversation_updated", args -> {
            if (args == null || args.length == 0 || !(args[0] instanceof JSONObject)) return;
            JSONObject obj = (JSONObject) args[0];
            long convId = RoomActionHelper.parseLongId(obj.opt("conversation_id"));
            JSONObject lastObj = obj.optJSONObject("last_message");
            Map<String, Object> lastMsg = lastObj != null ? jsonToMessageMap(lastObj) : null;
            if (convId > 0 && convId != activeConversationId) {
                markDelivered(convId);
            }
            mainHandler.post(() -> {
                for (Listener l : listeners) l.onConversationUpdated(convId, lastMsg);
            });
        });
    }

    private Map<String, Object> jsonToMessageMap(@NonNull JSONObject obj) {
        if (currentUserId <= 0 && appContext != null) {
            currentUserId = TokenManager.getUserId(appContext);
        }
        Map<String, Object> map = new HashMap<>();
        long id = RoomActionHelper.parseLongId(obj.opt("id"));
        long convId = RoomActionHelper.parseLongId(obj.opt("conversation_id"));
        long senderId = RoomActionHelper.parseLongId(obj.opt("sender_id"));
        boolean isRead = obj.optBoolean("is_read", false);
        boolean isDelivered = obj.optBoolean("is_delivered", false) || isRead;

        map.put("id", id);
        map.put("conversation_id", convId);
        map.put("sender_id", senderId);
        map.put("content", obj.optString("content", ""));
        map.put("message_type", obj.optString("message_type", "TEXT"));
        map.put("media_url", obj.optString("media_url", ""));
        map.put("is_delivered", isDelivered);
        map.put("is_read", isRead);
        map.put("created_at", obj.optString("created_at", ""));
        if (currentUserId > 0 && senderId > 0) {
            map.put("is_mine", senderId == currentUserId);
        }
        return map;
    }
}
