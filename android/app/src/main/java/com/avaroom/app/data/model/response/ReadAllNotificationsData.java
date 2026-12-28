package com.avaroom.app.data.model.response;

import com.google.gson.annotations.SerializedName;

public class ReadAllNotificationsData {

    @SerializedName("updated_count")
    private int updatedCount;

    public int getUpdatedCount() { return updatedCount; }
}
