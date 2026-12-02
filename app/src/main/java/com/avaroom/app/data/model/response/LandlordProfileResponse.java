package com.avaroom.app.data.model.response;

import com.google.gson.annotations.SerializedName;

public class LandlordProfileResponse {
    @SerializedName("id")
    private long id;

    @SerializedName("email")
    private String email;

    @SerializedName("full_name")
    private String fullName;

    @SerializedName("phone_number")
    private String phoneNumber;

    @SerializedName("avatar_url")
    private String avatarUrl;

    @SerializedName("status")
    private String status;

    @SerializedName("landlordProfile")
    private LandlordDetail landlordProfile;

    public long getId() { return id; }
    public String getEmail() { return email; }
    public String getFullName() { return fullName; }
    public String getPhoneNumber() { return phoneNumber; }
    public String getAvatarUrl() { return avatarUrl; }
    public String getStatus() { return status; }
    public LandlordDetail getLandlordProfile() { return landlordProfile; }

    public String getContactAddress() {
        return landlordProfile != null ? landlordProfile.contactAddress : null;
    }

    public static class LandlordDetail {
        @SerializedName("phone_number")
        private String phoneNumber;

        @SerializedName("contact_address")
        private String contactAddress;

        public String getPhoneNumber() { return phoneNumber; }
        public String getContactAddress() { return contactAddress; }
    }
}
