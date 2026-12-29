package com.avaroom.app.ui.landlord;

import android.graphics.Color;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;
import com.avaroom.app.R;
import com.avaroom.app.utils.RoomActionHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class LandlordMessageAdapter extends RecyclerView.Adapter<LandlordMessageAdapter.ViewHolder> {

    private static final int COLOR_STATUS_MUTED = Color.parseColor("#64748B");
    private static final int COLOR_STATUS_SEEN = Color.parseColor("#2563EB");

    private final List<Map<String, Object>> items = new ArrayList<>();

    public void setItems(List<Map<String, Object>> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    public void addItem(Map<String, Object> msg) {
        items.add(msg);
        notifyItemInserted(items.size() - 1);
    }

    /** Chèn hoặc cập nhật tin nhắn theo id để tránh trùng lặp khi vừa nhận socket vừa nhận HTTP/ack. */
    public boolean upsertMessage(@NonNull Map<String, Object> msg) {
        long msgId = RoomActionHelper.parseLongId(msg.get("id"));
        if (msgId > 0) {
            for (int i = items.size() - 1; i >= 0; i--) {
                long existingId = RoomActionHelper.parseLongId(items.get(i).get("id"));
                if (existingId == msgId) {
                    items.set(i, msg);
                    notifyItemChanged(i);
                    return false;
                }
            }
        }
        items.add(msg);
        notifyItemInserted(items.size() - 1);
        return true;
    }

    /** Thay thế tin nhắn tạm (Đang gửi...) bằng dữ liệu thật từ server hoặc xóa nếu socket đã thêm trước. */
    public void replaceTempMessage(@NonNull String tempId, @Nullable Map<String, Object> serverMsg) {
        int tempIdx = -1;
        for (int i = items.size() - 1; i >= 0; i--) {
            Object t = items.get(i).get("temp_id");
            if (tempId.equals(t)) {
                tempIdx = i;
                break;
            }
        }
        if (serverMsg == null) {
            if (tempIdx >= 0) {
                items.remove(tempIdx);
                notifyItemRemoved(tempIdx);
            }
            return;
        }
        long serverId = RoomActionHelper.parseLongId(serverMsg.get("id"));
        if (serverId > 0) {
            for (int i = items.size() - 1; i >= 0; i--) {
                if (i != tempIdx && RoomActionHelper.parseLongId(items.get(i).get("id")) == serverId) {
                    items.set(i, serverMsg);
                    notifyItemChanged(i);
                    if (tempIdx >= 0) {
                        items.remove(tempIdx);
                        notifyItemRemoved(tempIdx);
                    }
                    return;
                }
            }
        }
        if (tempIdx >= 0) {
            items.set(tempIdx, serverMsg);
            notifyItemChanged(tempIdx);
        } else {
            upsertMessage(serverMsg);
        }
    }

    /** Cập nhật toàn bộ tin đã gửi thành Đã nhận (khi đối phương online / nhận tin). */
    public void markOutgoingDelivered() {
        boolean changed = false;
        for (int i = 0; i < items.size(); i++) {
            Map<String, Object> msg = items.get(i);
            if (Boolean.TRUE.equals(msg.get("is_mine"))
                    && !Boolean.TRUE.equals(msg.get("is_delivered"))
                    && !"SENDING".equals(msg.get("client_status"))) {
                msg.put("is_delivered", Boolean.TRUE);
                changed = true;
            }
        }
        if (changed) notifyDataSetChanged();
    }

    /** Cập nhật toàn bộ tin đã gửi thành Đã xem (khi đối phương mở đọc). */
    public void markOutgoingRead() {
        boolean changed = false;
        for (int i = 0; i < items.size(); i++) {
            Map<String, Object> msg = items.get(i);
            if (Boolean.TRUE.equals(msg.get("is_mine"))
                    && !"SENDING".equals(msg.get("client_status"))
                    && (!Boolean.TRUE.equals(msg.get("is_read")) || !Boolean.TRUE.equals(msg.get("is_delivered")))) {
                msg.put("is_delivered", Boolean.TRUE);
                msg.put("is_read", Boolean.TRUE);
                changed = true;
            }
        }
        if (changed) notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_landlord_message, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map<String, Object> msg = items.get(position);
        boolean isMine = Boolean.TRUE.equals(msg.get("is_mine"));
        String content = msg.get("content") != null ? String.valueOf(msg.get("content")) : "";
        String timeStr = RoomActionHelper.formatIsoTimeToLocal(msg.get("created_at"));

        holder.layoutSent.setVisibility(isMine ? View.VISIBLE : View.GONE);
        holder.layoutReceived.setVisibility(isMine ? View.GONE : View.VISIBLE);

        if (isMine) {
            bindMedia(holder.layoutMediaSent, holder.ivMediaSent, holder.tvVideoSent, msg);
            holder.tvSent.setText(content);
            holder.tvSent.setVisibility(content.isEmpty() ? View.GONE : View.VISIBLE);
            bindSentStatus(holder.tvSentStatus, msg, timeStr);
        } else {
            bindMedia(holder.layoutMediaReceived, holder.ivMediaReceived, holder.tvVideoReceived, msg);
            holder.tvReceived.setText(content);
            holder.tvReceived.setVisibility(content.isEmpty() ? View.GONE : View.VISIBLE);
            if (holder.tvReceivedMeta != null) {
                if (!timeStr.isEmpty()) {
                    holder.tvReceivedMeta.setText(timeStr);
                    holder.tvReceivedMeta.setVisibility(View.VISIBLE);
                } else {
                    holder.tvReceivedMeta.setVisibility(View.GONE);
                }
            }
        }
    }

    private void bindSentStatus(@Nullable TextView tvStatus, @NonNull Map<String, Object> msg, @NonNull String timeStr) {
        if (tvStatus == null) return;
        String suffix = timeStr.isEmpty() ? "" : " · " + timeStr;
        if ("SENDING".equals(msg.get("client_status"))) {
            tvStatus.setText("Đang gửi...");
            tvStatus.setTextColor(COLOR_STATUS_MUTED);
            tvStatus.setTypeface(null, Typeface.NORMAL);
        } else if (Boolean.TRUE.equals(msg.get("is_read"))) {
            tvStatus.setText("✓✓ Đã xem" + suffix);
            tvStatus.setTextColor(COLOR_STATUS_SEEN);
            tvStatus.setTypeface(null, Typeface.BOLD);
        } else if (Boolean.TRUE.equals(msg.get("is_delivered"))) {
            tvStatus.setText("✓✓ Đã nhận" + suffix);
            tvStatus.setTextColor(COLOR_STATUS_MUTED);
            tvStatus.setTypeface(null, Typeface.NORMAL);
        } else {
            tvStatus.setText("✓ Đã gửi" + suffix);
            tvStatus.setTextColor(COLOR_STATUS_MUTED);
            tvStatus.setTypeface(null, Typeface.NORMAL);
        }
        tvStatus.setVisibility(View.VISIBLE);
    }

    private void bindMedia(@Nullable View container,
                           @Nullable android.widget.ImageView iv,
                           @Nullable TextView videoBadge,
                           @NonNull Map<String, Object> msg) {
        if (container == null || iv == null) return;
        String type = msg.get("message_type") != null ? String.valueOf(msg.get("message_type")) : "TEXT";
        String rawUrl = msg.get("media_url") != null ? String.valueOf(msg.get("media_url")) : "";
        String url = com.avaroom.app.data.remote.RetrofitClient.resolveMediaUrl(rawUrl);
        if (("IMAGE".equalsIgnoreCase(type) || "VIDEO".equalsIgnoreCase(type)) && url != null && !url.isEmpty()) {
            container.setVisibility(View.VISIBLE);
            boolean isVideo = "VIDEO".equalsIgnoreCase(type);
            if (videoBadge != null) videoBadge.setVisibility(isVideo ? View.VISIBLE : View.GONE);
            boolean isProtectedChatMedia = url.contains("/api/chat/media/");
            Object glideModel = url;
            if (isProtectedChatMedia) {
                String bearer = com.avaroom.app.utils.TokenManager.getToken(iv.getContext());
                if (bearer != null && !bearer.isEmpty()) {
                    glideModel = new com.bumptech.glide.load.model.GlideUrl(
                            url,
                            new com.bumptech.glide.load.model.LazyHeaders.Builder()
                                    .addHeader("Authorization", bearer)
                                    .build()
                    );
                }
            }
            com.bumptech.glide.Glide.with(iv.getContext())
                    .load(glideModel)
                    .centerCrop()
                    .into(iv);
            final Object clickGlideModel = glideModel;
            container.setOnClickListener(v -> {
                if (isProtectedChatMedia) {
                    showProtectedImagePreview(v.getContext(), clickGlideModel);
                    return;
                }
                try {
                    android.content.Intent intent = new android.content.Intent(
                            android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url));
                    intent.setDataAndType(android.net.Uri.parse(url), isVideo ? "video/*" : "image/*");
                    v.getContext().startActivity(intent);
                } catch (Exception ignored) {
                    v.getContext().startActivity(new android.content.Intent(
                            android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)));
                }
            });
        } else {
            container.setVisibility(View.GONE);
            container.setOnClickListener(null);
        }
    }

    private void showProtectedImagePreview(@NonNull android.content.Context context, @NonNull Object glideModel) {
        android.app.Dialog dialog = new android.app.Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        android.widget.ImageView fullView = new android.widget.ImageView(context);
        fullView.setBackgroundColor(Color.BLACK);
        fullView.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        fullView.setOnClickListener(v -> dialog.dismiss());
        dialog.setContentView(fullView, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        com.bumptech.glide.Glide.with(context).load(glideModel).into(fullView);
        dialog.show();
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final View layoutReceived, layoutSent, layoutMediaReceived, layoutMediaSent;
        final TextView tvReceived, tvSent, tvReceivedMeta, tvSentStatus, tvVideoReceived, tvVideoSent;
        final android.widget.ImageView ivMediaReceived, ivMediaSent;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            layoutReceived = itemView.findViewById(R.id.layout_msg_received);
            layoutSent = itemView.findViewById(R.id.layout_msg_sent);
            layoutMediaReceived = itemView.findViewById(R.id.layout_media_received);
            layoutMediaSent = itemView.findViewById(R.id.layout_media_sent);
            ivMediaReceived = itemView.findViewById(R.id.iv_msg_media_received);
            ivMediaSent = itemView.findViewById(R.id.iv_msg_media_sent);
            tvVideoReceived = itemView.findViewById(R.id.tv_video_badge_received);
            tvVideoSent = itemView.findViewById(R.id.tv_video_badge_sent);
            tvReceived = itemView.findViewById(R.id.tv_msg_received);
            tvSent = itemView.findViewById(R.id.tv_msg_sent);
            tvReceivedMeta = itemView.findViewById(R.id.tv_msg_received_meta);
            tvSentStatus = itemView.findViewById(R.id.tv_msg_sent_status);
        }
    }
}
