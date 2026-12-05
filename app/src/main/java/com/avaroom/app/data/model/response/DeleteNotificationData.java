package com.avaroom.app.data.model.response;

import com.google.gson.annotations.SerializedName;

public class DeleteNotificationData {

    @SerializedName("id")
    private long id;

    public long getId() { return id; }
}
