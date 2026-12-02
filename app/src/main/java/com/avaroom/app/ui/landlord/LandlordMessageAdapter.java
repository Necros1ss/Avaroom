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

public class LandlordMessageAdapter extends RecyclerView.Adapter<LandlordMessageAdapter.ViewHolder> {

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

        holder.layoutSent.setVisibility(isMine ? View.VISIBLE : View.GONE);
        holder.layoutReceived.setVisibility(isMine ? View.GONE : View.VISIBLE);
        if (isMine) holder.tvSent.setText(content);
        else holder.tvReceived.setText(content);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final View layoutReceived, layoutSent;
        final TextView tvReceived, tvSent;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            layoutReceived = itemView.findViewById(R.id.layout_msg_received);
            layoutSent = itemView.findViewById(R.id.layout_msg_sent);
            tvReceived = itemView.findViewById(R.id.tv_msg_received);
            tvSent = itemView.findViewById(R.id.tv_msg_sent);
        }
    }
}
