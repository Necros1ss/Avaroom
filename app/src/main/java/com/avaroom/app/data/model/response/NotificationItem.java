package com.avaroom.app.data.model.response;

import com.google.gson.annotations.SerializedName;

public class NotificationItem {

    @SerializedName("id")
    private long id;

    @SerializedName("user_id")
    private long userId;

    @SerializedName("title")
    private String title;

    @SerializedName("content")
    private String content;

    @SerializedName("type")
    private String type;

    @SerializedName("reference_id")
    private Long referenceId;

    @SerializedName("reference_type")
    private String referenceType;

    @SerializedName("is_read")
    private boolean isRead;

    @SerializedName("read_at")
    private String readAt;

    @SerializedName("created_at")
    private String createdAt;

    public long getId() { return id; }
    public long getUserId() { return userId; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public String getType() { return type; }
    public Long getReferenceId() { return referenceId; }
    public String getReferenceType() { return referenceType; }
    public boolean isRead() { return isRead; }
    public String getReadAt() { return readAt; }
    public String getCreatedAt() { return createdAt; }

    public void setRead(boolean read) { isRead = read; }
    public void setReadAt(String readAt) { this.readAt = readAt; }
}
