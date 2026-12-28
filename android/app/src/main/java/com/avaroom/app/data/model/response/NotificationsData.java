package com.avaroom.app.data.model.response;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class NotificationsData {

    @SerializedName("notifications")
    private List<NotificationItem> notifications;

    @SerializedName("unread_count")
    private int unreadCount;

    @SerializedName("pagination")
    private NotificationPagination pagination;

    public List<NotificationItem> getNotifications() { return notifications; }
    public int getUnreadCount() { return unreadCount; }
    public NotificationPagination getPagination() { return pagination; }
}
