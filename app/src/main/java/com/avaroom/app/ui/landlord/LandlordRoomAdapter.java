package com.avaroom.app.ui.landlord;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.avaroom.app.R;
import com.avaroom.app.data.model.response.RoomResponse;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;
import java.util.ArrayList;
import java.util.List;

/**
 * Adapter hiển thị danh sách phòng trọ của chủ trọ trong LandlordDashboardFragment.
 */
public class LandlordRoomAdapter extends RecyclerView.Adapter<LandlordRoomAdapter.RoomViewHolder> {

    public interface OnRoomActionListener {
        void onRoomClick(RoomResponse room);
        void onDeleteClick(RoomResponse room);
    }

    private final List<RoomResponse> rooms = new ArrayList<>();
    private final OnRoomActionListener listener;

    public LandlordRoomAdapter(OnRoomActionListener listener) {
        this.listener = listener;
    }

    public void setRooms(List<RoomResponse> newRooms) {
        rooms.clear();
        if (newRooms != null) {
            rooms.addAll(newRooms);
        }
        notifyDataSetChanged();
    }

    public void removeRoomById(long roomId) {
        for (int i = 0; i < rooms.size(); i++) {
            if (rooms.get(i).getId() == roomId) {
                rooms.remove(i);
                notifyItemRemoved(i);
                return;
            }
        }
    }

    @NonNull
    @Override
    public RoomViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_landlord_room, parent, false);
        return new RoomViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RoomViewHolder holder, int position) {
        holder.bind(rooms.get(position));
    }

    @Override
    public int getItemCount() {
        return rooms.size();
    }

    class RoomViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvRoomCode;
        private final TextView tvRoomStatus;
        private final ImageView ivThumbnail;
        private final TextView tvRoomArea;
        private final TextView tvRoomTitle;
        private final TextView tvRoomAddress;
        private final TextView tvRoomPrice;
        private final AppCompatButton btnDelete;
        private final AppCompatButton btnEdit;

        RoomViewHolder(@NonNull View itemView) {
            super(itemView);
            tvRoomCode = itemView.findViewById(R.id.tv_room_code);
            tvRoomStatus = itemView.findViewById(R.id.tv_room_status);
            ivThumbnail = itemView.findViewById(R.id.iv_room_thumbnail);
            tvRoomArea = itemView.findViewById(R.id.tv_room_area);
            tvRoomTitle = itemView.findViewById(R.id.tv_room_title);
            tvRoomAddress = itemView.findViewById(R.id.tv_room_address);
            tvRoomPrice = itemView.findViewById(R.id.tv_room_price);
            btnDelete = itemView.findViewById(R.id.btn_delete_room);
            btnEdit = itemView.findViewById(R.id.btn_edit_room);
        }

        void bind(RoomResponse room) {
            tvRoomCode.setText("AVR-" + room.getId());
            tvRoomTitle.setText(room.getTitle() != null ? room.getTitle() : "Phòng trọ");
            tvRoomAddress.setText(room.getAddress() != null && !room.getAddress().isEmpty()
                    ? room.getAddress() : "Chưa cập nhật địa chỉ");
            tvRoomPrice.setText(room.getFormattedPrice());
            tvRoomArea.setText(room.getFormattedArea());

            bindStatus(room.getStatus());

            String thumb = room.getThumbnailUrl();
            if (thumb != null && !thumb.isEmpty()) {
                Glide.with(itemView.getContext())
                        .load(thumb)
                        .placeholder(R.drawable.room_studio)
                        .transition(DrawableTransitionOptions.withCrossFade())
                        .centerCrop()
                        .into(ivThumbnail);
            } else {
                ivThumbnail.setImageResource(R.drawable.room_studio);
            }

            View.OnClickListener openDetail = v -> {
                if (listener != null) listener.onRoomClick(room);
            };
            itemView.setOnClickListener(openDetail);
            btnEdit.setOnClickListener(openDetail);

            btnDelete.setOnClickListener(v -> {
                if (listener != null) listener.onDeleteClick(room);
            });
        }

        private void bindStatus(String status) {
            String normalized = status != null ? status.toUpperCase() : "";
            switch (normalized) {
                case "AVAILABLE":
                    tvRoomStatus.setText("• Đang hiển thị • Còn trống");
                    tvRoomStatus.setBackgroundResource(R.drawable.bg_pill_blue);
                    tvRoomStatus.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.accent_blue));
                    break;
                case "RENTED":
                    tvRoomStatus.setText("• Đã có khách thuê");
                    tvRoomStatus.setBackgroundResource(R.drawable.bg_pill_gray);
                    tvRoomStatus.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.landlord_text_secondary));
                    break;
                case "PENDING":
                    tvRoomStatus.setText("• Chờ duyệt");
                    tvRoomStatus.setBackgroundResource(R.drawable.bg_pill_pink);
                    tvRoomStatus.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.accent_red));
                    break;
                default:
                    tvRoomStatus.setText(normalized.isEmpty() ? "• Đang cập nhật" : "• " + normalized);
                    tvRoomStatus.setBackgroundResource(R.drawable.bg_pill_gray);
                    tvRoomStatus.setTextColor(ContextCompat.getColor(itemView.getContext(), R.color.landlord_text_secondary));
                    break;
            }
        }
    }
}
