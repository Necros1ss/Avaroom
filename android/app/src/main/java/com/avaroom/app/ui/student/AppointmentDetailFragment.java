package com.avaroom.app.ui.student;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.AppointmentResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.utils.TokenManager;

import java.text.NumberFormat;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AppointmentDetailFragment extends Fragment {

    private AppointmentResponse currentAppt;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_student_appointment_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (getArguments() != null) {
            currentAppt = (AppointmentResponse) getArguments().getSerializable("appointment_data");
            long apptId = getArguments().getLong("appointment_id", currentAppt != null ? currentAppt.getId() : -1L);
            if (currentAppt != null) bindAppointment(view, currentAppt);
            if (apptId > 0) loadAppointmentDetail(view, apptId);
        }

        View btnBack = view.findViewById(R.id.btn_back_appointment_detail);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        }

        View.OnClickListener openRoomDetail = v -> {
            long roomId = currentAppt != null && currentAppt.getRoom() != null ? currentAppt.getRoom().getId() : -1L;
            if (roomId <= 0) {
                Toast.makeText(requireContext(), "Không tìm thấy mã phòng", Toast.LENGTH_SHORT).show();
                return;
            }
            Bundle args = new Bundle();
            args.putLong("room_id", roomId);
            Navigation.findNavController(v).navigate(R.id.action_appointmentDetail_to_roomDetail, args);
        };

        View cardRoom = view.findViewById(R.id.card_room_detail_appointment);
        if (cardRoom != null) cardRoom.setOnClickListener(openRoomDetail);

        View btn360 = view.findViewById(R.id.btn_view_360);
        if (btn360 != null) btn360.setOnClickListener(openRoomDetail);

        View btnMap = view.findViewById(R.id.btn_directions_map);
        if (btnMap != null) {
            btnMap.setOnClickListener(v -> {
                String address = currentAppt != null && currentAppt.getRoom() != null
                        ? currentAppt.getRoom().getAddress() : null;
                if ((address == null || address.trim().isEmpty()) && currentAppt != null && currentAppt.getRoom() != null) {
                    address = currentAppt.getRoom().getTitle();
                }
                com.avaroom.app.utils.RoomActionHelper.openGoogleMapsDirections(requireContext(), null, null, address);
            });
        }

        View btnCall = view.findViewById(R.id.btn_call_host_detail);
        if (btnCall != null) {
            btnCall.setOnClickListener(v -> {
                String phone = currentAppt != null && currentAppt.getLandlord() != null
                        ? currentAppt.getLandlord().getPhoneNumber() : null;
                if (phone != null && !phone.trim().isEmpty()) {
                    startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.trim())));
                } else {
                    Toast.makeText(requireContext(), "Chủ trọ chưa cập nhật số điện thoại", Toast.LENGTH_SHORT).show();
                }
            });
        }

        View btnChat = view.findViewById(R.id.btn_chat_host_detail);
        if (btnChat != null) {
            btnChat.setOnClickListener(v -> {
                long landlordId = currentAppt != null && currentAppt.getLandlord() != null ? currentAppt.getLandlord().getId() : -1L;
                long roomId = currentAppt != null && currentAppt.getRoom() != null ? currentAppt.getRoom().getId() : -1L;
                String partnerName = currentAppt != null && currentAppt.getLandlord() != null ? currentAppt.getLandlord().getFullName() : "Chủ trọ";
                String roomTitle = currentAppt != null && currentAppt.getRoom() != null ? currentAppt.getRoom().getTitle() : "";
                com.avaroom.app.utils.RoomActionHelper.openChatWithLandlord(
                        this, landlordId, roomId, partnerName, roomTitle, R.id.action_appointmentDetail_to_chat);
            });
        }
    }

    private void loadAppointmentDetail(View view, long id) {
        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) return;
        RetrofitClient.getApiService().getStudentAppointmentDetail(token, id)
                .enqueue(new Callback<ApiResponse<AppointmentResponse>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<AppointmentResponse>> call,
                                           @NonNull Response<ApiResponse<AppointmentResponse>> response) {
                        if (!isAdded() || getView() == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                            currentAppt = response.body().getData();
                            bindAppointment(view, currentAppt);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<AppointmentResponse>> call, @NonNull Throwable t) {}
                });
    }

    private void bindAppointment(View view, AppointmentResponse appt) {
        TextView tvStatus = view.findViewById(R.id.tv_appt_detail_status);
        TextView tvCode = view.findViewById(R.id.tv_appt_detail_code);
        TextView tvTime = view.findViewById(R.id.tv_appt_detail_time);
        TextView tvDate = view.findViewById(R.id.tv_appt_detail_date);
        TextView tvRoomTitle = view.findViewById(R.id.tv_appt_detail_room_title);
        TextView tvPrice = view.findViewById(R.id.tv_appt_detail_price);
        TextView tvAddress = view.findViewById(R.id.tv_appt_detail_address);

        if (tvStatus != null) {
            tvStatus.setText(com.avaroom.app.utils.RoomActionHelper.formatAppointmentStatus(appt.getStatus()));
        }
        if (tvCode != null) tvCode.setText("#AVR-" + appt.getId());
        if (tvTime != null) {
            String start = appt.getStartTime() != null ? appt.getStartTime() : "--:--";
            tvTime.setText(com.avaroom.app.utils.RoomActionHelper.formatShortTime(start));
        }
        if (tvDate != null) {
            tvDate.setText(appt.getAppointmentDate() != null ? appt.getAppointmentDate() : "");
        }
        bindCountdownBadge(view, appt.getStatus(), appt.getAppointmentDate(), appt.getStartTime());
        android.widget.ImageView ivRoom = view.findViewById(R.id.iv_appt_detail_room);
        TextView tvRoomType = view.findViewById(R.id.tv_appt_detail_room_type);
        TextView tvRoomCode = view.findViewById(R.id.tv_appt_detail_room_code);
        TextView tvRoomArea = view.findViewById(R.id.tv_appt_detail_room_area);
        if (appt.getRoom() != null) {
            if (tvRoomTitle != null && appt.getRoom().getTitle() != null) tvRoomTitle.setText(appt.getRoom().getTitle());
            if (tvAddress != null && appt.getRoom().getAddress() != null) tvAddress.setText(appt.getRoom().getAddress());
            if (tvPrice != null && appt.getRoom().getPrice() > 0) {
                long p = (long) appt.getRoom().getPrice();
                tvPrice.setText(NumberFormat.getNumberInstance(new Locale("vi", "VN")).format(p) + "đ");
            }
            if (tvRoomCode != null && appt.getRoom().getId() > 0) {
                tvRoomCode.setText("#AVR-" + appt.getRoom().getId());
                tvRoomCode.setVisibility(View.VISIBLE);
            }
            if (tvRoomType != null) {
                String rs = appt.getRoom().getRoomStatus();
                tvRoomType.setText(rs != null && !rs.isEmpty()
                        ? com.avaroom.app.utils.RoomActionHelper.formatRoomStatus(rs) : "Phòng trọ");
            }
            if (tvRoomArea != null) tvRoomArea.setVisibility(View.GONE);
            if (ivRoom != null && appt.getRoom().getThumbnailUrl() != null && !appt.getRoom().getThumbnailUrl().isEmpty()) {
                com.bumptech.glide.Glide.with(this)
                        .load(appt.getRoom().getThumbnailUrl())
                        .placeholder(R.drawable.student_img_room_1)
                        .centerCrop()
                        .into(ivRoom);
            }
        }
        View noteLayout = view.findViewById(R.id.layout_appt_host_note);
        TextView tvNoteLabel = view.findViewById(R.id.tv_appt_note_label);
        TextView tvNoteBody = view.findViewById(R.id.tv_appt_note_body);
        if (noteLayout != null && tvNoteBody != null) {
            String note = appt.getRejectionReason() != null && !appt.getRejectionReason().trim().isEmpty()
                    ? appt.getRejectionReason().trim()
                    : (appt.getCancellationReason() != null && !appt.getCancellationReason().trim().isEmpty()
                    ? appt.getCancellationReason().trim()
                    : (appt.getStudentNote() != null ? appt.getStudentNote().trim() : ""));
            if (!note.isEmpty()) {
                if (tvNoteLabel != null) {
                    tvNoteLabel.setText(appt.getRejectionReason() != null && !appt.getRejectionReason().trim().isEmpty()
                            ? "📢 Lý do từ chủ trọ:"
                            : (appt.getCancellationReason() != null && !appt.getCancellationReason().trim().isEmpty()
                            ? "📢 Lý do hủy:" : "📝 Lời nhắn của bạn:"));
                }
                tvNoteBody.setText(note);
                noteLayout.setVisibility(View.VISIBLE);
            } else {
                noteLayout.setVisibility(View.GONE);
            }
        }
        TextView btnReschedule = view.findViewById(R.id.btn_reschedule_appt_detail);
        TextView btnWriteReview = view.findViewById(R.id.btn_write_review_appt_detail);
        String stUpper = appt.getStatus() != null ? appt.getStatus().toUpperCase(Locale.ROOT) : "";
        boolean canReschedule = "PENDING".equals(stUpper) || "CONFIRMED".equals(stUpper);
        boolean canReview = "COMPLETED".equals(stUpper);
        if (btnReschedule != null) {
            btnReschedule.setVisibility(canReschedule ? View.VISIBLE : View.GONE);
            btnReschedule.setOnClickListener(v -> {
                Bundle args = new Bundle();
                args.putLong("appointment_id", appt.getId());
                args.putSerializable("appointment_data", appt);
                Navigation.findNavController(v).navigate(R.id.action_appointmentDetail_to_changeAppointment, args);
            });
        }
        if (btnWriteReview != null) {
            btnWriteReview.setVisibility(canReview ? View.VISIBLE : View.GONE);
            btnWriteReview.setOnClickListener(v -> {
                if (appt.getRoom() == null || appt.getRoom().getId() <= 0) {
                    Toast.makeText(requireContext(), "Không tìm thấy thông tin phòng", Toast.LENGTH_SHORT).show();
                    return;
                }
                Bundle args = new Bundle();
                args.putLong("room_id", appt.getRoom().getId());
                if (appt.getRoom().getTitle() != null) args.putString("room_title", appt.getRoom().getTitle());
                Navigation.findNavController(v).navigate(R.id.action_appointmentDetail_to_writeReview, args);
            });
        }
        TextView tvLandlordName = view.findViewById(R.id.tv_appt_landlord_name);
        TextView tvLandlordSub = view.findViewById(R.id.tv_appt_landlord_sub);
        if (appt.getLandlord() != null) {
            String hostName = appt.getLandlord().getFullName();
            String hostPhone = appt.getLandlord().getPhoneNumber();
            if (tvLandlordName != null && hostName != null && !hostName.trim().isEmpty()) {
                tvLandlordName.setText(hostName.trim());
            }
            if (tvLandlordSub != null) {
                tvLandlordSub.setText(hostPhone != null && !hostPhone.trim().isEmpty()
                        ? "SĐT: " + hostPhone.trim() + " • Chính chủ"
                        : "Chủ trọ chính chủ");
            }
        }
    }

    private void bindCountdownBadge(View view, String status, String dateStr, String startTimeStr) {
        View badge = view.findViewById(R.id.layout_appt_countdown);
        TextView tvTitle = view.findViewById(R.id.tv_appt_countdown_title);
        TextView tvSub = view.findViewById(R.id.tv_appt_countdown_sub);
        if (badge == null || tvTitle == null || tvSub == null) return;

        if ("COMPLETED".equals(status) || "CANCELLED".equals(status) || "REJECTED".equals(status)
                || dateStr == null || dateStr.trim().isEmpty()) {
            badge.setVisibility(View.GONE);
            return;
        }

        String timePart = (startTimeStr != null && startTimeStr.length() >= 5) ? startTimeStr.substring(0, 5) : "00:00";
        try {
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
            java.util.Date apptDate = sdf.parse(dateStr.trim() + " " + timePart);
            if (apptDate == null) {
                badge.setVisibility(View.GONE);
                return;
            }
            long diffMs = apptDate.getTime() - System.currentTimeMillis();
            badge.setVisibility(View.VISIBLE);
            if (diffMs <= 0) {
                badge.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF64748B));
                tvTitle.setText("Đã qua giờ hẹn");
                tvSub.setText("Lịch hẹn đã quá thời gian");
            } else if (diffMs < 24L * 3600_000L) {
                long hours = Math.max(1L, diffMs / 3600_000L);
                badge.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFDC2626));
                tvTitle.setText("⏳ Còn " + hours + " giờ nữa");
                tvSub.setText("Đúng hẹn để giữ ưu tiên");
            } else {
                long days = Math.max(1L, diffMs / (24L * 3600_000L));
                badge.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF1D4ED8));
                tvTitle.setText("⏳ Còn " + days + " ngày nữa");
                tvSub.setText("Đúng hẹn để giữ ưu tiên");
            }
        } catch (java.text.ParseException e) {
            badge.setVisibility(View.GONE);
        }
    }
}
