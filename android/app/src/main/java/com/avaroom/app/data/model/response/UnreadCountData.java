package com.avaroom.app.data.model.response;

import com.google.gson.annotations.SerializedName;

public class UnreadCountData {

    @SerializedName("unread_count")
    private int unreadCount;

    public int getUnreadCount() { return unreadCount; }
}
