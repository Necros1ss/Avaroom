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
        private final TextView avatar;
        private final TextView date;
        private final TextView rating;
        private final TextView comment;
        private final TextView reply;
        private final View replyContainer;

        ReviewViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.tv_review_student);
            avatar = itemView.findViewById(R.id.tv_review_avatar);
            date = itemView.findViewById(R.id.tv_review_date);
            rating = itemView.findViewById(R.id.tv_review_rating);
            comment = itemView.findViewById(R.id.tv_review_comment);
            reply = itemView.findViewById(R.id.tv_review_landlord_reply);
            replyContainer = itemView.findViewById(R.id.layout_review_reply);
        }

        static String stars(int r) {
            r = Math.max(0, Math.min(5, r));
            return "★★★★★".substring(0, r) + "☆☆☆☆☆".substring(0, 5 - r);
        }

        void bind(ReviewResponse review) {
            ReviewResponse.StudentInfo student = review.getStudent();
            String fullName = student != null && student.getFullName() != null
                    && !student.getFullName().trim().isEmpty() ? student.getFullName().trim() : "Sinh viên";
            name.setText(fullName);
            avatar.setText(fullName.substring(0, 1).toUpperCase());
            rating.setText(stars(review.getRating()));
            String created = review.getCreatedAt();
            if (created != null && created.length() >= 10) {
                String[] p = created.substring(0, 10).split("-");
                date.setText(p.length == 3 ? p[2] + "/" + p[1] + "/" + p[0] : created);
            } else {
                date.setText("");
            }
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
