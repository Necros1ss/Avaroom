package com.avaroom.app.ui.landlord;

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
import com.avaroom.app.utils.TokenManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class LandlordConversationAdapter extends RecyclerView.Adapter<LandlordConversationAdapter.ViewHolder> {

    public interface OnConversationClickListener {
        void onConversationClick(Map<String, Object> conv);
    }

    private final List<Map<String, Object>> items = new ArrayList<>();
    private final OnConversationClickListener listener;

    public LandlordConversationAdapter(OnConversationClickListener listener) {
        this.listener = listener;
    }

    public void setItems(List<Map<String, Object>> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    /** Cập nhật ngay tin nhắn cuối + thời gian + đưa hội thoại lên đầu khi có sự kiện realtime. */
    @SuppressWarnings("unchecked")
    public boolean applyRealtimeLastMessage(long conversationId,
                                            @Nullable Map<String, Object> lastMessage,
                                            long currentUserId) {
        if (conversationId <= 0 || lastMessage == null) return false;
        int foundIdx = -1;
        for (int i = 0; i < items.size(); i++) {
            if (RoomActionHelper.parseLongId(items.get(i).get("id")) == conversationId) {
                foundIdx = i;
                break;
            }
        }
        if (foundIdx < 0) return false;

        Map<String, Object> conv = items.get(foundIdx);
        conv.put("last_message", lastMessage);
        Object createdAt = lastMessage.get("created_at");
        if (createdAt != null) {
            conv.put("last_message_at", createdAt);
        }
        long senderId = RoomActionHelper.parseLongId(lastMessage.get("sender_id"));
        if (currentUserId > 0 && senderId > 0 && senderId != currentUserId) {
            int unread = RoomActionHelper.parseIntValue(conv.get("unread_count"));
            conv.put("unread_count", unread + 1);
        }

        if (foundIdx > 0) {
            items.remove(foundIdx);
            items.add(0, conv);
            notifyItemMoved(foundIdx, 0);
            notifyItemChanged(0);
        } else {
            notifyItemChanged(0);
        }
        return true;
    }

    /** Cập nhật trạng thái Đã nhận / Đã xem cho tin nhắn cuối trong danh sách hội thoại. */
    @SuppressWarnings("unchecked")
    public void updateConversationStatus(long conversationId, boolean delivered, boolean read) {
        for (int i = 0; i < items.size(); i++) {
            Map<String, Object> conv = items.get(i);
            if (RoomActionHelper.parseLongId(conv.get("id")) == conversationId) {
                Object rawLast = conv.get("last_message");
                if (rawLast instanceof Map) {
                    Map<String, Object> lastMsg = (Map<String, Object>) rawLast;
                    if (delivered) lastMsg.put("is_delivered", Boolean.TRUE);
                    if (read) {
                        lastMsg.put("is_delivered", Boolean.TRUE);
                        lastMsg.put("is_read", Boolean.TRUE);
                    }
                    notifyItemChanged(i);
                }
                break;
            }
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_landlord_conversation, parent, false);
        return new ViewHolder(v);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map<String, Object> conv = items.get(position);
        Map<String, Object> partner = conv.get("partner") instanceof Map ? (Map<String, Object>) conv.get("partner") : null;
        Map<String, Object> lastMsg = conv.get("last_message") instanceof Map ? (Map<String, Object>) conv.get("last_message") : null;

        String fallbackName = partner != null && "LANDLORD".equals(String.valueOf(partner.get("role")))
                ? "Chủ trọ" : "Sinh viên";
        String name = partner != null && partner.get("full_name") != null
                ? String.valueOf(partner.get("full_name")) : fallbackName;
        holder.tvName.setText(name);

        Map<String, Object> room = conv.get("room") instanceof Map ? (Map<String, Object>) conv.get("room") : null;
        if (room != null && (room.get("title") != null || room.get("id") != null)) {
            String roomTitle = room.get("title") != null ? String.valueOf(room.get("title")).trim() : "";
            long roomId = RoomActionHelper.parseLongId(room.get("id"));
            String label = !roomTitle.isEmpty() ? "🏠 " + roomTitle : "🏠 Phòng #AVR-" + roomId;
            holder.tvRoomTag.setText(label);
            holder.tvRoomTag.setVisibility(View.VISIBLE);
        } else {
            holder.tvRoomTag.setVisibility(View.GONE);
        }

        String content = "Chưa có tin nhắn";
        if (lastMsg != null && lastMsg.get("content") != null) {
            String rawContent = String.valueOf(lastMsg.get("content"));
            long myId = TokenManager.getUserId(holder.itemView.getContext());
            long senderId = RoomActionHelper.parseLongId(lastMsg.get("sender_id"));
            if (myId > 0 && senderId == myId) {
                String prefix;
                if (Boolean.TRUE.equals(lastMsg.get("is_read"))) {
                    prefix = "✓✓ Đã xem · ";
                } else if (Boolean.TRUE.equals(lastMsg.get("is_delivered"))) {
                    prefix = "✓✓ Đã nhận · ";
                } else {
                    prefix = "✓ Đã gửi · ";
                }
                content = prefix + rawContent;
            } else {
                content = rawContent;
            }
        }
        holder.tvLastMsg.setText(content);

        Object timeRaw = (lastMsg != null && lastMsg.get("created_at") != null)
                ? lastMsg.get("created_at")
                : conv.get("last_message_at");
        holder.tvTime.setText(RoomActionHelper.formatIsoTimeToLocal(timeRaw));

        int unread = RoomActionHelper.parseIntValue(conv.get("unread_count"));
        holder.tvUnread.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);
        if (unread > 0) holder.tvUnread.setText(String.valueOf(unread));
        holder.tvLastMsg.setTypeface(null, unread > 0 ? Typeface.BOLD : Typeface.NORMAL);

        holder.itemView.setOnClickListener(v -> listener.onConversationClick(conv));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvName, tvRoomTag, tvTime, tvLastMsg, tvUnread;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tv_conv_name);
            tvRoomTag = itemView.findViewById(R.id.tv_conv_room_tag);
            tvTime = itemView.findViewById(R.id.tv_conv_time);
            tvLastMsg = itemView.findViewById(R.id.tv_conv_last_msg);
            tvUnread = itemView.findViewById(R.id.tv_conv_unread);
        }
    }
}
