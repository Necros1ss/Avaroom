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
        default void onCallClick(AppointmentResponse appt) {}
        default void onChatClick(AppointmentResponse appt) {}
        default void onDirectionsClick(AppointmentResponse appt) {}
        default void onRescheduleClick(AppointmentResponse appt) {}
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
        holder.tvStudent.setText(studentName);
        if (holder.tvStudentSub != null) {
            String phone = (appt.getStudent() != null && appt.getStudent().getPhoneNumber() != null
                    && !appt.getStudent().getPhoneNumber().isEmpty())
                    ? appt.getStudent().getPhoneNumber() : "Sinh viên xác thực";
            holder.tvStudentSub.setText(phone);
        }

        String roomTitle = (appt.getRoom() != null && appt.getRoom().getTitle() != null)
                ? appt.getRoom().getTitle() : "Phòng trọ";
        long roomId = appt.getRoom() != null ? appt.getRoom().getId() : 0;
        holder.tvRoom.setText(roomTitle);
        if (holder.tvRoomCode != null) {
            holder.tvRoomCode.setText("#AVR-" + roomId);
        }
        if (holder.tvNote != null) {
            String note = appt.getStudentNote();
            if (note != null && !note.trim().isEmpty()) {
                holder.tvNote.setText("\"" + note.trim() + "\"");
                holder.tvNote.setVisibility(View.VISIBLE);
            } else {
                holder.tvNote.setVisibility(View.GONE);
            }
        }

        String status = appt.getStatus() != null ? appt.getStatus().toUpperCase() : "PENDING";
        bindStatus(holder, ctx, status);

        holder.itemView.setOnClickListener(v -> listener.onItemClick(appt));
        holder.btnConfirm.setOnClickListener(v -> listener.onConfirmClick(appt, holder.getAdapterPosition()));
        holder.btnReject.setOnClickListener(v -> listener.onRejectClick(appt, holder.getAdapterPosition()));
        if (holder.btnQuickCall != null) holder.btnQuickCall.setOnClickListener(v -> listener.onCallClick(appt));
        if (holder.btnQuickChat != null) holder.btnQuickChat.setOnClickListener(v -> listener.onChatClick(appt));
        if (holder.btnQuickDirections != null) holder.btnQuickDirections.setOnClickListener(v -> listener.onDirectionsClick(appt));
        if (holder.btnQuickReschedule != null) {
            holder.btnQuickReschedule.setOnClickListener(v -> listener.onRescheduleClick(appt));
        }
    }

    private void bindStatus(ViewHolder holder, Context ctx, String status) {
        boolean isPending = "PENDING".equals(status);
        holder.layoutActions.setVisibility(isPending ? View.VISIBLE : View.GONE);
        if (holder.layoutQuickActions != null) {
            holder.layoutQuickActions.setVisibility(isPending ? View.GONE : View.VISIBLE);
        }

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
        final TextView tvTime, tvStatus, tvStudent, tvStudentSub, tvRoom, tvRoomCode, tvNote;
        final View layoutActions, layoutQuickActions, btnReject, btnConfirm;
        final View btnQuickCall, btnQuickChat, btnQuickDirections, btnQuickReschedule;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTime = itemView.findViewById(R.id.tv_appt_time);
            tvStatus = itemView.findViewById(R.id.tv_appt_status);
            tvStudent = itemView.findViewById(R.id.tv_appt_student);
            tvStudentSub = itemView.findViewById(R.id.tv_appt_student_sub);
            tvRoom = itemView.findViewById(R.id.tv_appt_room);
            tvRoomCode = itemView.findViewById(R.id.tv_appt_room_code);
            tvNote = itemView.findViewById(R.id.tv_appt_note);
            layoutActions = itemView.findViewById(R.id.layout_appt_actions);
            layoutQuickActions = itemView.findViewById(R.id.layout_appt_quick_actions);
            btnQuickCall = itemView.findViewById(R.id.btn_quick_call);
            btnQuickChat = itemView.findViewById(R.id.btn_quick_chat);
            btnQuickDirections = itemView.findViewById(R.id.btn_quick_directions);
            btnQuickReschedule = itemView.findViewById(R.id.btn_quick_reschedule);
            btnReject = itemView.findViewById(R.id.btn_reject_appt);
            btnConfirm = itemView.findViewById(R.id.btn_confirm_appt);
        }
    }
}
