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
    public String getPhoneNumber() {
        if (phoneNumber != null && !phoneNumber.isEmpty()) return phoneNumber;
        return landlordProfile != null ? landlordProfile.phoneNumber : null;
    }
    public String getAvatarUrl() { return avatarUrl; }
    public String getStatus() { return status; }
    public LandlordDetail getLandlordProfile() { return landlordProfile; }

    public String getContactAddress() {
        return landlordProfile != null ? landlordProfile.contactAddress : null;
    }

    public String getIdentityCardNumber() {
        return landlordProfile != null ? landlordProfile.identityCardNumber : null;
    }

    public String getCccdFullName() {
        return landlordProfile != null ? landlordProfile.cccdFullName : null;
    }

    public String getDateOfBirth() {
        return landlordProfile != null ? landlordProfile.dateOfBirth : null;
    }

    public String getGender() {
        return landlordProfile != null ? landlordProfile.gender : null;
    }

    public String getPlaceOfOrigin() {
        return landlordProfile != null ? landlordProfile.placeOfOrigin : null;
    }

    public String getPlaceOfResidence() {
        return landlordProfile != null ? landlordProfile.placeOfResidence : null;
    }

    public String getIssueDate() {
        return landlordProfile != null ? landlordProfile.issueDate : null;
    }

    public String getIssuePlace() {
        return landlordProfile != null ? landlordProfile.issuePlace : null;
    }

    public String getBankName() {
        return landlordProfile != null ? landlordProfile.bankName : null;
    }

    public String getBankAccountNumber() {
        return landlordProfile != null ? landlordProfile.bankAccountNumber : null;
    }

    public String getBankAccountHolder() {
        return landlordProfile != null ? landlordProfile.bankAccountHolder : null;
    }

    public boolean hasCccdInfo() {
        String idNum = getIdentityCardNumber();
        return idNum != null && !idNum.trim().isEmpty();
    }

    public static class LandlordDetail {
        @SerializedName("phone_number")
        private String phoneNumber;

        @SerializedName("contact_address")
        private String contactAddress;

        @SerializedName("identity_card_number")
        private String identityCardNumber;

        @SerializedName("cccd_full_name")
        private String cccdFullName;

        @SerializedName("date_of_birth")
        private String dateOfBirth;

        @SerializedName("gender")
        private String gender;

        @SerializedName("place_of_origin")
        private String placeOfOrigin;

        @SerializedName("place_of_residence")
        private String placeOfResidence;

        @SerializedName("issue_date")
        private String issueDate;

        @SerializedName("issue_place")
        private String issuePlace;

        @SerializedName("bank_name")
        private String bankName;

        @SerializedName("bank_account_number")
        private String bankAccountNumber;

        @SerializedName("bank_account_holder")
        private String bankAccountHolder;

        public String getPhoneNumber() { return phoneNumber; }
        public String getContactAddress() { return contactAddress; }
        public String getIdentityCardNumber() { return identityCardNumber; }
        public String getCccdFullName() { return cccdFullName; }
        public String getDateOfBirth() { return dateOfBirth; }
        public String getGender() { return gender; }
        public String getPlaceOfOrigin() { return placeOfOrigin; }
        public String getPlaceOfResidence() { return placeOfResidence; }
        public String getIssueDate() { return issueDate; }
        public String getIssuePlace() { return issuePlace; }
        public String getBankName() { return bankName; }
        public String getBankAccountNumber() { return bankAccountNumber; }
        public String getBankAccountHolder() { return bankAccountHolder; }
    }
}
