package com.avaroom.app.ui.landlord;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.avaroom.app.R;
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

        String name = partner != null && partner.get("full_name") != null
                ? String.valueOf(partner.get("full_name")) : "Sinh viên";
        holder.tvName.setText(name);

        String content = lastMsg != null && lastMsg.get("content") != null
                ? String.valueOf(lastMsg.get("content")) : "Chưa có tin nhắn";
        holder.tvLastMsg.setText(content);

        String time = conv.get("last_message_at") != null ? String.valueOf(conv.get("last_message_at")) : "";
        holder.tvTime.setText(time.length() >= 16 ? time.substring(11, 16) : "");

        int unread = conv.get("unread_count") instanceof Number ? ((Number) conv.get("unread_count")).intValue() : 0;
        holder.tvUnread.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);
        if (unread > 0) holder.tvUnread.setText(String.valueOf(unread));

        holder.itemView.setOnClickListener(v -> listener.onConversationClick(conv));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvName, tvTime, tvLastMsg, tvUnread;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tv_conv_name);
            tvTime = itemView.findViewById(R.id.tv_conv_time);
            tvLastMsg = itemView.findViewById(R.id.tv_conv_last_msg);
            tvUnread = itemView.findViewById(R.id.tv_conv_unread);
        }
    }
}
