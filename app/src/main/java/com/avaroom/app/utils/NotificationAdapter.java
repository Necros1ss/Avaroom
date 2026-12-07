package com.avaroom.app.utils;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.avaroom.app.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Adapter dùng chung hiển thị danh sách thông báo cho Sinh viên và Chủ trọ.
 */
public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.ViewHolder> {

    public interface OnNotificationClickListener {
        void onClick(Map<String, Object> item);
    }

    private final List<Map<String, Object>> items = new ArrayList<>();
    private final OnNotificationClickListener listener;

    public NotificationAdapter(OnNotificationClickListener listener) {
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
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_notification_row, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Map<String, Object> item = items.get(position);
        String title = item.get("title") != null ? String.valueOf(item.get("title")) : "Thông báo";
        String body = item.get("body") != null ? String.valueOf(item.get("body")) : "";
        String time = RoomActionHelper.formatIsoTimeToLocal(item.get("created_at"));
        boolean isRead = Boolean.TRUE.equals(item.get("is_read"));

        holder.tvTitle.setText(title);
        holder.tvBody.setText(body);
        holder.tvTime.setText(time);
        holder.dotUnread.setVisibility(isRead ? View.GONE : View.VISIBLE);
        ViewCompat.setStateDescription(holder.itemView, isRead ? "Đã đọc" : "Chưa đọc");
        holder.itemView.setAlpha(isRead ? 0.72f : 1.0f);
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onClick(item);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvTitle, tvBody, tvTime;
        final View dotUnread;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tv_notif_title);
            tvBody = itemView.findViewById(R.id.tv_notif_body);
            tvTime = itemView.findViewById(R.id.tv_notif_time);
            dotUnread = itemView.findViewById(R.id.view_notif_unread_dot);
        }
    }
}
