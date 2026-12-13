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
    private View roomHeaderCard;
    private int roomDetailActionId = 0;
    private long currentRoomId = -1L;
    private final androidx.activity.result.ActivityResultLauncher<androidx.activity.result.PickVisualMediaRequest> mediaPickerLauncher;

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

        this.mediaPickerLauncher = fragment.registerForActivityResult(
                new androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
                uri -> {
                    if (uri != null && isViewActive()) {
                        uploadAndSendMedia(uri);
                    }
                }
        );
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

    public void bindRoomHeader(@NonNull View root, @Nullable android.os.Bundle args, int detailActionId) {
        this.roomHeaderCard = root.findViewById(com.avaroom.app.R.id.card_chat_room_header);
        this.roomDetailActionId = detailActionId;

        if (this.roomHeaderCard != null && args != null) {
            long rId = args.getLong("room_id", -1L);
            String rTitle = args.getString("room_title", "");
            String rPrice = args.getString("room_price", "");
            String rStatus = args.getString("room_status", "");
            String rThumb = args.getString("room_thumbnail", "");
            if (rId > 0 || !rTitle.isEmpty()) {
                Map<String, Object> initial = new HashMap<>();
                if (rId > 0) initial.put("id", rId);
                if (!rTitle.isEmpty()) initial.put("title", rTitle);
                if (!rPrice.isEmpty()) initial.put("price_text", rPrice);
                if (!rStatus.isEmpty()) initial.put("room_status", rStatus);
                if (!rThumb.isEmpty()) initial.put("thumbnail_url", rThumb);
                applyRoomHeaderMap(initial);
            }
        }

        if (conversationId > 0 && fragment.isAdded()) {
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
                                    Map<String, Object> conv = response.body().getData();
                                    Object p = conv.get("partner");
                                    if ((partnerPhone == null || partnerPhone.isEmpty())
                                            && p instanceof Map && ((Map<?, ?>) p).get("phone_number") != null) {
                                        partnerPhone = String.valueOf(((Map<?, ?>) p).get("phone_number")).trim();
                                    }
                                    Object r = conv.get("room");
                                    if (r instanceof Map) {
                                        applyRoomHeaderMap((Map<?, ?>) r);
                                    }
                                }
                            }

                            @Override
                            public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {}
                        });
            }
        }
    }

    private void applyRoomHeaderMap(@NonNull Map<?, ?> room) {
        if (roomHeaderCard == null || !fragment.isAdded()) return;
        long rId = RoomActionHelper.parseLongId(room.get("id"));
        if (rId > 0) currentRoomId = rId;
        String title = room.get("title") != null ? String.valueOf(room.get("title")).trim() : "";
        if (title.isEmpty() && currentRoomId <= 0) {
            roomHeaderCard.setVisibility(View.GONE);
            return;
        }
        roomHeaderCard.setVisibility(View.VISIBLE);

        android.widget.TextView tvCode = roomHeaderCard.findViewById(com.avaroom.app.R.id.tv_chat_room_code);
        android.widget.TextView tvTitle = roomHeaderCard.findViewById(com.avaroom.app.R.id.tv_chat_room_title);
        android.widget.TextView tvPrice = roomHeaderCard.findViewById(com.avaroom.app.R.id.tv_chat_room_price);
        android.widget.TextView tvStatus = roomHeaderCard.findViewById(com.avaroom.app.R.id.tv_chat_room_status);
        android.widget.ImageView ivThumb = roomHeaderCard.findViewById(com.avaroom.app.R.id.iv_chat_room_thumb);

        if (tvCode != null) {
            tvCode.setText(currentRoomId > 0 ? "AVR-" + currentRoomId : "PHÒNG TRỌ");
        }
        if (tvTitle != null) {
            tvTitle.setText(!title.isEmpty() ? title : "Phòng trọ #" + currentRoomId);
        }
        if (tvPrice != null) {
            Object rawPriceText = room.get("price_text");
            Object rawPrice = room.get("price");
            if (rawPriceText != null && !String.valueOf(rawPriceText).trim().isEmpty()) {
                tvPrice.setText(String.valueOf(rawPriceText).trim());
            } else if (rawPrice instanceof Number && ((Number) rawPrice).longValue() > 0) {
                String p = java.text.NumberFormat.getNumberInstance(new Locale("vi", "VN"))
                        .format(((Number) rawPrice).longValue());
                tvPrice.setText(p + "đ/tháng");
            } else {
                tvPrice.setText("Thỏa thuận");
            }
        }
        if (tvStatus != null) {
            Object rawStatusObj = room.get("room_status") != null ? room.get("room_status") : room.get("status");
            String rawStatus = rawStatusObj != null ? String.valueOf(rawStatusObj) : "AVAILABLE";
            tvStatus.setText(RoomActionHelper.formatRoomStatus(rawStatus));
        }
        if (ivThumb != null && room.get("thumbnail_url") != null) {
            String thumb = RetrofitClient.resolveMediaUrl(String.valueOf(room.get("thumbnail_url")));
            if (thumb != null && !thumb.isEmpty()) {
                com.bumptech.glide.Glide.with(fragment)
                        .load(thumb)
                        .placeholder(com.avaroom.app.R.drawable.student_img_room_1)
                        .centerCrop()
                        .into(ivThumb);
            }
        }
        roomHeaderCard.setOnClickListener(v -> {
            if (roomDetailActionId != 0 && currentRoomId > 0) {
                android.os.Bundle args = new android.os.Bundle();
                args.putLong("room_id", currentRoomId);
                androidx.navigation.Navigation.findNavController(v).navigate(roomDetailActionId, args);
            }
        });
    }

    public void bindAttachButton(@Nullable View attachBtn) {
        if (attachBtn == null) return;
        attachBtn.setOnClickListener(v -> {
            if (!isViewActive() || isSending) return;
            mediaPickerLauncher.launch(new androidx.activity.result.PickVisualMediaRequest.Builder()
                    .setMediaType(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageAndVideo.INSTANCE)
                    .build());
        });
    }

    private void uploadAndSendMedia(@NonNull Uri uri) {
        if (!isViewActive() || conversationId <= 0) return;
        String token = TokenManager.getToken(fragment.requireContext());
        if (token == null || token.isEmpty()) return;

        isSending = true;
        Toast.makeText(fragment.requireContext(), "Đang tải tệp lên...", Toast.LENGTH_SHORT).show();
        final android.content.Context appCtx = fragment.requireContext().getApplicationContext();
        final String mime = appCtx.getContentResolver().getType(uri);
        final boolean isVideo = mime != null && mime.startsWith("video/");

        ImageCompressUtils.runAsync(() -> {
            byte[] bytes;
            String fileName;
            String mediaTypeHeader;
            if (isVideo) {
                bytes = readStreamBytes(appCtx, uri, 25 * 1024 * 1024);
                fileName = "chat_video.mp4";
                mediaTypeHeader = mime;
            } else {
                bytes = ImageCompressUtils.compressUriToJpeg(appCtx, uri, 1440, 82, 2 * 1024 * 1024);
                fileName = "chat_image.jpg";
                mediaTypeHeader = "image/jpeg";
            }

            fallbackHandler.post(() -> {
                if (!isViewActive()) {
                    isSending = false;
                    return;
                }
                if (bytes == null || bytes.length == 0) {
                    isSending = false;
                    Toast.makeText(fragment.requireContext(), "Không thể đọc tệp hoặc tệp vượt quá 25MB", Toast.LENGTH_SHORT).show();
                    return;
                }
                okhttp3.RequestBody reqBody = okhttp3.RequestBody.create(bytes, okhttp3.MediaType.parse(mediaTypeHeader));
                okhttp3.MultipartBody.Part part = okhttp3.MultipartBody.Part.createFormData("file", fileName, reqBody);
                RetrofitClient.getApiService().uploadChatMedia(token, part)
                        .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                            @Override
                            public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                                   @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                                if (!isViewActive()) {
                                    isSending = false;
                                    return;
                                }
                                if (response.isSuccessful() && response.body() != null
                                        && response.body().isSuccess() && response.body().getData() != null) {
                                    Object rawUrl = response.body().getData().get("url");
                                    Object rawType = response.body().getData().get("media_type");
                                    String url = rawUrl != null ? String.valueOf(rawUrl) : "";
                                    String mType = rawType != null ? String.valueOf(rawType) : (isVideo ? "VIDEO" : "IMAGE");
                                    sendMediaMessage(token, url, mType);
                                } else {
                                    isSending = false;
                                    Toast.makeText(fragment.requireContext(), "Tải tệp thất bại (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                                }
                            }

                            @Override
                            public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                                isSending = false;
                                if (isViewActive()) {
                                    Toast.makeText(fragment.requireContext(), "Lỗi tải tệp: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                                }
                            }
                        });
            });
        });
    }

    private void sendMediaMessage(@NonNull String token, @NonNull String mediaUrl, @NonNull String mediaType) {
        Map<String, String> body = new HashMap<>();
        body.put("content", "");
        body.put("message_type", mediaType);
        body.put("media_url", mediaUrl);

        RetrofitClient.getApiService().sendMessage(token, conversationId, body)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        isSending = false;
                        if (!isViewActive()) return;
                        if (response.isSuccessful() && response.body() != null
                                && response.body().isSuccess() && response.body().getData() != null) {
                            Map<String, Object> serverMsg = response.body().getData();
                            serverMsg.put("is_mine", Boolean.TRUE);
                            adapter.upsertMessage(serverMsg);
                            if (adapter.getItemCount() > 0) {
                                recyclerView.scrollToPosition(adapter.getItemCount() - 1);
                            }
                        } else {
                            Toast.makeText(fragment.requireContext(), "Gửi tệp thất bại", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        isSending = false;
                        if (isViewActive()) {
                            Toast.makeText(fragment.requireContext(), "Lỗi gửi tệp: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    @Nullable
    private static byte[] readStreamBytes(@NonNull android.content.Context ctx, @NonNull Uri uri, int maxBytes) {
        try (java.io.InputStream is = ctx.getContentResolver().openInputStream(uri);
             java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream()) {
            if (is == null) return null;
            byte[] buf = new byte[8192];
            int total = 0;
            int read;
            while ((read = is.read(buf)) != -1) {
                total += read;
                if (total > maxBytes) return null;
                bos.write(buf, 0, read);
            }
            return bos.toByteArray();
        } catch (Exception e) {
            return null;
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
