package com.avaroom.app.ui.common;

import android.graphics.Color;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.RecyclerView;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.NotificationItem;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class NotificationsAdapter extends RecyclerView.Adapter<NotificationsAdapter.ViewHolder> {

    public interface OnNotificationActionListener {
        void onNotificationClick(@NonNull NotificationItem item);
        void onDeleteClick(@NonNull NotificationItem item);
    }

    private static final int COLOR_UNREAD_BG = Color.parseColor("#F0F6FF");
    private static final int COLOR_READ_BG = Color.WHITE;
    private static final int COLOR_READ_TITLE = Color.parseColor("#45474C");
    private static final int COLOR_UNREAD_TITLE = Color.parseColor("#040505");

    private final List<NotificationItem> items = new ArrayList<>();
    private final OnNotificationActionListener listener;

    public NotificationsAdapter(@NonNull OnNotificationActionListener listener) {
        this.listener = listener;
    }

    public void setItems(@Nullable List<NotificationItem> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    public void appendItems(@Nullable List<NotificationItem> list) {
        if (list == null || list.isEmpty()) return;
        int start = items.size();
        items.addAll(list);
        notifyItemRangeInserted(start, list.size());
    }

    public void markItemRead(long id, @Nullable String readAt) {
        for (int i = 0; i < items.size(); i++) {
            NotificationItem item = items.get(i);
            if (item.getId() == id) {
                item.setRead(true);
                if (readAt != null) item.setReadAt(readAt);
                notifyItemChanged(i);
                break;
            }
        }
    }

    public void markAllRead() {
        boolean changed = false;
        for (NotificationItem item : items) {
            if (!item.isRead()) {
                item.setRead(true);
                changed = true;
            }
        }
        if (changed) notifyDataSetChanged();
    }

    public void removeItem(long id) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId() == id) {
                items.remove(i);
                notifyItemRemoved(i);
                break;
            }
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_notification, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        NotificationItem item = items.get(position);
        boolean unread = !item.isRead();

        holder.card.setCardBackgroundColor(unread ? COLOR_UNREAD_BG : COLOR_READ_BG);
        holder.unreadDot.setVisibility(unread ? View.VISIBLE : View.GONE);
        holder.tvReadState.setVisibility(unread ? View.VISIBLE : View.GONE);

        bindTypeBadge(holder.tvType, item.getType());
        holder.tvTime.setText(formatTimestamp(item.getCreatedAt()));

        holder.tvTitle.setText(item.getTitle() != null ? item.getTitle() : "");
        holder.tvTitle.setTypeface(null, unread ? Typeface.BOLD : Typeface.NORMAL);
        holder.tvTitle.setTextColor(unread ? COLOR_UNREAD_TITLE : COLOR_READ_TITLE);

        holder.tvContent.setText(item.getContent() != null ? item.getContent() : "");

        holder.card.setOnClickListener(v -> listener.onNotificationClick(item));
        holder.btnDelete.setOnClickListener(v -> listener.onDeleteClick(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private static void bindTypeBadge(@NonNull TextView tv, @Nullable String type) {
        if ("APPOINTMENT".equals(type)) {
            tv.setText("📅 LỊCH HẸN");
            tv.setTextColor(Color.parseColor("#1D4ED8"));
        } else if ("ROOM_APPROVAL".equals(type)) {
            tv.setText("🏠 DUYỆT PHÒNG");
            tv.setTextColor(Color.parseColor("#047857"));
        } else if ("REPORT_UPDATE".equals(type)) {
            tv.setText("🛡️ BÁO CÁO");
            tv.setTextColor(Color.parseColor("#B45309"));
        } else if ("CHAT_MESSAGE".equals(type)) {
            tv.setText("💬 TIN NHẮN");
            tv.setTextColor(Color.parseColor("#7C3AED"));
        } else {
            tv.setText("🔔 HỆ THỐNG");
            tv.setTextColor(Color.parseColor("#0D1C2E"));
        }
    }

    private static String formatTimestamp(@Nullable String raw) {
        if (raw == null || raw.trim().isEmpty()) return "";
        String normalized = raw.trim().replaceAll("(\\.\\d{3})\\d+", "$1");
        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd'T'HH:mm:ss.SSSX",
                "yyyy-MM-dd'T'HH:mm:ssX",
                "yyyy-MM-dd HH:mm:ss"
        };
        for (String p : patterns) {
            try {
                SimpleDateFormat parser = new SimpleDateFormat(p, Locale.US);
                if (!p.endsWith("X")) parser.setTimeZone(TimeZone.getTimeZone("UTC"));
                Date d = parser.parse(normalized);
                if (d != null) {
                    return new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(d);
                }
            } catch (Exception ignored) {}
        }
        return normalized.length() >= 16 ? normalized.substring(0, 16).replace('T', ' ') : normalized;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final CardView card;
        final View unreadDot;
        final TextView tvType, tvTime, btnDelete, tvTitle, tvContent, tvReadState;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.card_notification);
            unreadDot = itemView.findViewById(R.id.view_notif_unread_dot);
            tvType = itemView.findViewById(R.id.tv_notif_type);
            tvTime = itemView.findViewById(R.id.tv_notif_time);
            btnDelete = itemView.findViewById(R.id.btn_delete_notif);
            tvTitle = itemView.findViewById(R.id.tv_notif_title);
            tvContent = itemView.findViewById(R.id.tv_notif_content);
            tvReadState = itemView.findViewById(R.id.tv_notif_read_state);
        }
    }
}
