package com.avaroom.app.ui.landlord;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ReviewResponse;

import java.util.ArrayList;
import java.util.List;

public class LandlordReviewAdapter extends RecyclerView.Adapter<LandlordReviewAdapter.ReviewViewHolder> {
    public interface OnReplyClickListener {
        void onReply(ReviewResponse review, String reply);
    }

    private final List<ReviewResponse> reviews = new ArrayList<>();
    private final OnReplyClickListener listener;

    public LandlordReviewAdapter(OnReplyClickListener listener) {
        this.listener = listener;
    }

    public void setReviews(List<ReviewResponse> newReviews) {
        reviews.clear();
        if (newReviews != null) reviews.addAll(newReviews);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ReviewViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_landlord_review, parent, false);
        return new ReviewViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ReviewViewHolder holder, int position) {
        holder.bind(reviews.get(position));
    }

    @Override
    public int getItemCount() {
        return reviews.size();
    }

    class ReviewViewHolder extends RecyclerView.ViewHolder {
        private final TextView roomTitle;
        private final TextView studentName;
        private final TextView rating;
        private final TextView comment;
        private final EditText reply;
        private final Button submit;

        ReviewViewHolder(@NonNull View itemView) {
            super(itemView);
            roomTitle = itemView.findViewById(R.id.tv_landlord_review_room);
            studentName = itemView.findViewById(R.id.tv_landlord_review_student);
            rating = itemView.findViewById(R.id.tv_landlord_review_rating);
            comment = itemView.findViewById(R.id.tv_landlord_review_comment);
            reply = itemView.findViewById(R.id.et_landlord_review_reply);
            submit = itemView.findViewById(R.id.btn_landlord_review_reply);
        }

        void bind(ReviewResponse review) {
            ReviewResponse.RoomInfo room = review.getRoom();
            ReviewResponse.StudentInfo student = review.getStudent();
            roomTitle.setText(room != null && room.getTitle() != null ? room.getTitle() : "Phòng trọ");
            studentName.setText(student != null && student.getFullName() != null
                    ? student.getFullName() : "Sinh viên");
            rating.setText("★ " + review.getRating() + "/5");
            comment.setText(review.getComment() != null ? review.getComment() : "");
            reply.setText(review.getLandlordReply() != null ? review.getLandlordReply() : "");
            submit.setText(TextUtils.isEmpty(review.getLandlordReply()) ? "Gửi phản hồi" : "Cập nhật phản hồi");
            submit.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onReply(review, reply.getText().toString().trim());
                }
            });
        }
    }
}
