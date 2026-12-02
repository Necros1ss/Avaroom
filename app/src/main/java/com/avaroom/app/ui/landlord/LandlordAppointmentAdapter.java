package com.avaroom.app.ui.landlord;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.avaroom.app.R;
import com.avaroom.app.data.model.response.AppointmentResponse;
import java.util.ArrayList;
import java.util.List;

public class LandlordAppointmentAdapter extends RecyclerView.Adapter<LandlordAppointmentAdapter.ViewHolder> {

    public interface OnAppointmentActionListener {
        void onItemClick(AppointmentResponse appt);
        void onConfirmClick(AppointmentResponse appt, int position);
        void onRejectClick(AppointmentResponse appt, int position);
    }

    private final List<AppointmentResponse> items = new ArrayList<>();
    private final OnAppointmentActionListener listener;

    public LandlordAppointmentAdapter(OnAppointmentActionListener listener) {
        this.listener = listener;
    }

    public void setItems(List<AppointmentResponse> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    public void updateStatusAt(int position, String newStatus) {
        if (position >= 0 && position < items.size()) {
            items.get(position).setStatus(newStatus);
            notifyItemChanged(position);
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_landlord_appointment, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        AppointmentResponse appt = items.get(position);
        Context ctx = holder.itemView.getContext();

        String time = appt.getStartTime() != null ? appt.getStartTime() : "";
        String date = appt.getAppointmentDate() != null ? appt.getAppointmentDate() : "";
        holder.tvTime.setText(time + " • " + date);

        String studentName = (appt.getStudent() != null && appt.getStudent().getFullName() != null)
                ? appt.getStudent().getFullName() : "Sinh viên";
        String phone = (appt.getStudent() != null && appt.getStudent().getPhoneNumber() != null)
                ? " (" + appt.getStudent().getPhoneNumber() + ")" : "";
        holder.tvStudent.setText(studentName + phone);

        String roomTitle = (appt.getRoom() != null && appt.getRoom().getTitle() != null)
                ? appt.getRoom().getTitle() : "Phòng trọ";
        long roomId = appt.getRoom() != null ? appt.getRoom().getId() : 0;
        holder.tvRoom.setText("Phòng: " + roomTitle + " • #AVR-" + roomId);

        String status = appt.getStatus() != null ? appt.getStatus().toUpperCase() : "PENDING";
        bindStatus(holder, ctx, status);

        holder.itemView.setOnClickListener(v -> listener.onItemClick(appt));
        holder.btnConfirm.setOnClickListener(v -> listener.onConfirmClick(appt, holder.getAdapterPosition()));
        holder.btnReject.setOnClickListener(v -> listener.onRejectClick(appt, holder.getAdapterPosition()));
    }

    private void bindStatus(ViewHolder holder, Context ctx, String status) {
        boolean isPending = "PENDING".equals(status);
        holder.layoutActions.setVisibility(isPending ? View.VISIBLE : View.GONE);

        switch (status) {
            case "CONFIRMED":
                holder.tvStatus.setText("Đã xác nhận ✔");
                holder.tvStatus.setTextColor(ctx.getResources().getColor(R.color.accent_green, null));
                break;
            case "REJECTED":
                holder.tvStatus.setText("Đã từ chối");
                holder.tvStatus.setTextColor(ctx.getResources().getColor(R.color.accent_red, null));
                break;
            case "CANCELLED":
                holder.tvStatus.setText("Đã hủy");
                holder.tvStatus.setTextColor(ctx.getResources().getColor(R.color.text_muted, null));
                break;
            case "COMPLETED":
                holder.tvStatus.setText("Hoàn thành");
                holder.tvStatus.setTextColor(ctx.getResources().getColor(R.color.accent_green, null));
                break;
            default:
                holder.tvStatus.setText("Chờ xác nhận");
                holder.tvStatus.setTextColor(ctx.getResources().getColor(R.color.accent_blue, null));
                break;
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvTime, tvStatus, tvStudent, tvRoom;
        final View layoutActions, btnReject, btnConfirm;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTime = itemView.findViewById(R.id.tv_appt_time);
            tvStatus = itemView.findViewById(R.id.tv_appt_status);
            tvStudent = itemView.findViewById(R.id.tv_appt_student);
            tvRoom = itemView.findViewById(R.id.tv_appt_room);
            layoutActions = itemView.findViewById(R.id.layout_appt_actions);
            btnReject = itemView.findViewById(R.id.btn_reject_appt);
            btnConfirm = itemView.findViewById(R.id.btn_confirm_appt);
        }
    }
}
