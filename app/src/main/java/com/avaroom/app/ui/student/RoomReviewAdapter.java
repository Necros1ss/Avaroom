package com.avaroom.app.ui.student;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ReviewResponse;

import java.util.ArrayList;
import java.util.List;

public class RoomReviewAdapter extends RecyclerView.Adapter<RoomReviewAdapter.ReviewViewHolder> {
    private final List<ReviewResponse> reviews = new ArrayList<>();

    public void setReviews(List<ReviewResponse> newReviews) {
        reviews.clear();
        if (newReviews != null) reviews.addAll(newReviews);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ReviewViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_room_review, parent, false);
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

    static class ReviewViewHolder extends RecyclerView.ViewHolder {
        private final TextView name;
        private final TextView rating;
        private final TextView comment;
        private final TextView reply;
        private final View replyContainer;

        ReviewViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.tv_review_student);
            rating = itemView.findViewById(R.id.tv_review_rating);
            comment = itemView.findViewById(R.id.tv_review_comment);
            reply = itemView.findViewById(R.id.tv_review_landlord_reply);
            replyContainer = itemView.findViewById(R.id.layout_review_reply);
        }

        void bind(ReviewResponse review) {
            ReviewResponse.StudentInfo student = review.getStudent();
            name.setText(student != null && student.getFullName() != null
                    ? student.getFullName() : "Sinh viên");
            rating.setText("★ " + review.getRating() + "/5");
            comment.setText(review.getComment() != null ? review.getComment() : "");
            String landlordReply = review.getLandlordReply();
            replyContainer.setVisibility(landlordReply == null || landlordReply.trim().isEmpty()
                    ? View.GONE : View.VISIBLE);
            if (replyContainer.getVisibility() == View.VISIBLE) {
                reply.setText(landlordReply);
            }
        }
    }
}
