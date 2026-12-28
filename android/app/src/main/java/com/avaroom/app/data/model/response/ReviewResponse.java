package com.avaroom.app.data.model.response;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;
import java.util.List;

public class ReviewResponse implements Serializable {
    @SerializedName("id")
    private long id;

    @SerializedName("room_id")
    private long roomId;

    @SerializedName("rating")
    private int rating;

    @SerializedName("comment")
    private String comment;

    @SerializedName("landlord_reply")
    private String landlordReply;

    @SerializedName("replied_at")
    private String repliedAt;

    @SerializedName("created_at")
    private String createdAt;

    @SerializedName("student")
    private StudentInfo student;

    @SerializedName("room")
    private RoomInfo room;

    public long getId() { return id; }
    public long getRoomId() { return roomId; }
    public int getRating() { return rating; }
    public String getComment() { return comment; }
    public String getLandlordReply() { return landlordReply; }
    public String getRepliedAt() { return repliedAt; }
    public String getCreatedAt() { return createdAt; }
    public StudentInfo getStudent() { return student; }
    public RoomInfo getRoom() { return room; }

    public static class StudentInfo implements Serializable {
        @SerializedName("id")
        private long id;

        @SerializedName("full_name")
        private String fullName;

        @SerializedName("avatar_url")
        private String avatarUrl;

        public long getId() { return id; }
        public String getFullName() { return fullName; }
        public String getAvatarUrl() { return avatarUrl; }
    }

    public static class RoomInfo implements Serializable {
        @SerializedName("id")
        private long id;

        @SerializedName("title")
        private String title;

        public long getId() { return id; }
        public String getTitle() { return title; }
    }

    public static class ReviewsData implements Serializable {
        @SerializedName("reviews")
        private List<ReviewResponse> reviews;

        @SerializedName("summary")
        private Summary summary;

        @SerializedName("can_review")
        private boolean canReview;

        public List<ReviewResponse> getReviews() { return reviews; }
        public Summary getSummary() { return summary; }
        public boolean isCanReview() { return canReview; }
    }

    public static class Summary implements Serializable {
        @SerializedName("average_rating")
        private double averageRating;

        @SerializedName("review_count")
        private int reviewCount;

        public double getAverageRating() { return averageRating; }
        public int getReviewCount() { return reviewCount; }
    }
}
