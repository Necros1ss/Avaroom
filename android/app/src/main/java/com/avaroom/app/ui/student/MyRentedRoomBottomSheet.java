package com.avaroom.app.ui.student;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.AppointmentResponse;
import com.avaroom.app.data.model.response.RoommatePost;
import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * BottomSheet hiển thị phòng đang thuê + khu vực Tìm bạn ở ghép.
 */
public final class MyRentedRoomBottomSheet {

    private MyRentedRoomBottomSheet() {}

    public interface Actions {
        void onOpenCreateRoommatePost();
        void onOpenEditRoommatePost();
        void onConfirmCloseRoommatePost(@NonNull Runnable onClosedSuccess);
        void onViewAppointments();
    }

    public static void show(@NonNull Context context,
                            @Nullable AppointmentResponse.AppointmentRoom room,
                            @Nullable RoommatePost activePost,
                            @Nullable Actions actions) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View view = LayoutInflater.from(context).inflate(R.layout.bottom_sheet_my_rented_room, null);
        dialog.setContentView(view);

        ImageView ivThumb = view.findViewById(R.id.iv_rented_room_thumb);
        TextView tvTitle = view.findViewById(R.id.tv_rented_room_title);
        TextView tvPrice = view.findViewById(R.id.tv_rented_room_price);
        TextView tvAddress = view.findViewById(R.id.tv_rented_room_address);

        if (room != null) {
            tvTitle.setText(room.getTitle() != null ? room.getTitle() : "Phòng đang thuê");
            NumberFormat nf = NumberFormat.getNumberInstance(new Locale("vi", "VN"));
            tvPrice.setText(nf.format(Math.round(room.getPrice())) + " đ/tháng");
            tvAddress.setText(room.getAddress() != null ? room.getAddress() : "Đang cập nhật địa chỉ");
            if (room.getThumbnailUrl() != null && !room.getThumbnailUrl().isEmpty()) {
                Glide.with(context).load(room.getThumbnailUrl())
                        .placeholder(R.drawable.student_img_room_1)
                        .centerCrop()
                        .into(ivThumb);
            }
        }

        boolean isRoommatePosted = activePost != null && activePost.isActive();
        View layoutNotPosted = view.findViewById(R.id.layout_roommate_not_posted);
        View layoutPosted = view.findViewById(R.id.layout_roommate_posted);
        TextView tvInterested = view.findViewById(R.id.tv_roommate_interested_count);
        layoutNotPosted.setVisibility(isRoommatePosted ? View.GONE : View.VISIBLE);
        layoutPosted.setVisibility(isRoommatePosted ? View.VISIBLE : View.GONE);
        if (isRoommatePosted && tvInterested != null) {
            tvInterested.setText(activePost.getInterestedCount() + " người quan tâm");
        }

        view.findViewById(R.id.btn_close_rented_sheet).setOnClickListener(v -> dialog.dismiss());

        view.findViewById(R.id.btn_post_roommate).setOnClickListener(v -> {
            dialog.dismiss();
            if (actions != null) actions.onOpenCreateRoommatePost();
        });

        view.findViewById(R.id.btn_edit_roommate_post).setOnClickListener(v -> {
            dialog.dismiss();
            if (actions != null) actions.onOpenEditRoommatePost();
        });

        view.findViewById(R.id.btn_stop_roommate_search).setOnClickListener(v -> {
            new android.app.AlertDialog.Builder(context)
                    .setTitle("Đóng tin tìm bạn ở ghép?")
                    .setMessage("Bạn đã tìm đủ bạn ở ghép? Tin đăng sẽ được đóng và không còn hiển thị với các sinh viên khác.")
                    .setPositiveButton("Đóng tin", (d, w) -> {
                        if (actions != null) {
                            actions.onConfirmCloseRoommatePost(() -> {
                                layoutPosted.setVisibility(View.GONE);
                                layoutNotPosted.setVisibility(View.VISIBLE);
                            });
                        }
                    })
                    .setNegativeButton("Hủy", null)
                    .show();
        });

        view.findViewById(R.id.btn_view_appointments_secondary).setOnClickListener(v -> {
            dialog.dismiss();
            if (actions != null) actions.onViewAppointments();
        });

        dialog.show();
    }
}
