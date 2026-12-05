package com.avaroom.app.data.model.response;

import com.google.gson.annotations.SerializedName;

public class NotificationPagination {

    @SerializedName("page")
    private int page;

    @SerializedName("limit")
    private int limit;

    @SerializedName("total")
    private int total;

    @SerializedName("total_pages")
    private int totalPages;

    @SerializedName("has_more")
    private boolean hasMore;

    public int getPage() { return page; }
    public int getLimit() { return limit; }
    public int getTotal() { return total; }
    public int getTotalPages() { return totalPages; }
    public boolean isHasMore() { return hasMore; }
}
