package com.avaroom.app.data.model.response;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Model bài đăng tìm bạn ở ghép, đồng bộ tên trường với bảng roommate_posts.
 */
public class RoommatePost implements Serializable {

    public enum Status {
        ACTIVE,
        CLOSED
    }

    @SerializedName("id")
    private long id;

    @SerializedName("room_id")
    private long rentedRoomId;

    @SerializedName("author_id")
    private long hostUserId;

    @SerializedName("title")
    private String title;

    @SerializedName("needed_count")
    private int neededCount;

    @SerializedName("price_per_person")
    private long pricePerPerson;

    @SerializedName("gender_preference")
    private String genderPreference;

    @SerializedName("lifestyle_tags")
    private List<String> lifestyleTags = new ArrayList<>();

    @SerializedName("move_in_date")
    private String moveInDate;

    @SerializedName("description")
    private String description;

    @SerializedName("status")
    private Status status = Status.ACTIVE;

    @SerializedName("interested_count")
    private int interestedCount;

    @SerializedName("created_at")
    private String createdAt;

    public RoommatePost() {}

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getRentedRoomId() { return rentedRoomId; }
    public void setRentedRoomId(long rentedRoomId) { this.rentedRoomId = rentedRoomId; }

    public long getHostUserId() { return hostUserId; }
    public void setHostUserId(long hostUserId) { this.hostUserId = hostUserId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public int getNeededCount() { return neededCount; }
    public void setNeededCount(int neededCount) { this.neededCount = neededCount; }

    public long getPricePerPerson() { return pricePerPerson; }
    public void setPricePerPerson(long pricePerPerson) { this.pricePerPerson = pricePerPerson; }

    public String getGenderPreference() { return genderPreference; }
    public void setGenderPreference(String genderPreference) { this.genderPreference = genderPreference; }

    public List<String> getLifestyleTags() { return lifestyleTags; }
    public void setLifestyleTags(List<String> lifestyleTags) {
        this.lifestyleTags = lifestyleTags != null ? new ArrayList<>(lifestyleTags) : new ArrayList<>();
    }

    public String getMoveInDate() { return moveInDate; }
    public void setMoveInDate(String moveInDate) { this.moveInDate = moveInDate; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status != null ? status : Status.ACTIVE; }

    public boolean isActive() { return status == Status.ACTIVE; }

    public int getInterestedCount() { return interestedCount; }
    public void setInterestedCount(int interestedCount) { this.interestedCount = interestedCount; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
