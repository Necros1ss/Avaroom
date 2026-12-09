package com.avaroom.app.data.model.response;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
import java.util.List;

/**
 * Model dữ liệu một phòng trọ trả về từ API GET /api/rooms
 */
public class RoomResponse implements Serializable {

    @SerializedName("id")
    private long id;

    @SerializedName("landlord_id")
    private long landlordId;

    @SerializedName("title")
    private String title;

    @SerializedName("description")
    private String description;

    @SerializedName("address")
    private String address;

    @SerializedName("district")
    private String district;

    @SerializedName("city")
    private String city;

    @SerializedName("price")
    private long price;

    @SerializedName("deposit")
    private Long deposit;

    @SerializedName("electricity_cost")
    private Long electricityCost;

    @SerializedName("water_cost")
    private Long waterCost;

    @SerializedName("internet_cost")
    private Long internetCost;

    @SerializedName("parking_fee")
    private Long parkingFee;

    @SerializedName("area")
    private float area;

    @SerializedName("room_type")
    private String roomType;

    @SerializedName("max_occupants")
    private int maxOccupants;

    @SerializedName("has_wifi")
    private boolean hasWifi;

    @SerializedName("has_ac")
    private boolean hasAc;

    @SerializedName("has_parking")
    private boolean hasParking;

    @SerializedName("has_private_bathroom")
    private boolean hasPrivateBathroom;

    @SerializedName("has_kitchen")
    private boolean hasKitchen;

    @SerializedName("has_security")
    private boolean hasSecurity;

    @SerializedName("thumbnail_url")
    private String thumbnailUrl;

    @SerializedName("image_urls")
    private List<String> imageUrls;

    @SerializedName("status")
    private String status;

    @SerializedName("latitude")
    private double latitude;

    @SerializedName("longitude")
    private double longitude;

    @SerializedName("average_rating")
    private Float averageRating;

    @SerializedName("review_count")
    private int reviewCount;

    @SerializedName("landlord")
    private LandlordInfo landlord;

    @SerializedName("created_at")
    private String createdAt;

    @SerializedName("available_slots")
    private List<String> availableSlots;

    @SerializedName("amenities")
    private List<String> amenities;

    @SerializedName("distance_km")
    private Double distanceKm;

    @SerializedName("gender_requirement")
    private String genderRequirement;

    @SerializedName("lifestyle_tags")
    private List<String> lifestyleTags;

    @SerializedName("recommendation")
    private RecommendationInfo recommendation;

    // ── Getters ────────────────────────────────────────────────────────────────

    public long getId() { return id; }
    public long getLandlordId() { return landlordId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getAddress() { return address; }
    public String getDistrict() { return district; }
    public String getCity() { return city; }
    public long getPrice() { return price; }
    public Long getDeposit() { return deposit; }
    public Long getElectricityCost() { return electricityCost; }
    public Long getWaterCost() { return waterCost; }
    public Long getInternetCost() { return internetCost; }
    public Long getParkingFee() { return parkingFee; }
    public float getArea() { return area; }
    public List<String> getAvailableSlots() { return availableSlots; }
    public List<String> getAmenities() { return amenities; }
    public Double getDistanceKm() { return distanceKm; }
    public String getRoomType() { return roomType; }
    public int getMaxOccupants() { return maxOccupants; }
    public boolean isHasWifi() { return hasWifi; }
    public boolean isHasAc() { return hasAc; }
    public boolean isHasParking() { return hasParking; }
    public boolean isHasPrivateBathroom() { return hasPrivateBathroom; }
    public boolean isHasKitchen() { return hasKitchen; }
    public boolean isHasSecurity() { return hasSecurity; }
    public String getThumbnailUrl() { return com.avaroom.app.data.remote.RetrofitClient.resolveMediaUrl(thumbnailUrl); }
    public List<String> getImageUrls() {
        if (imageUrls == null) return null;
        java.util.List<String> resolved = new java.util.ArrayList<>(imageUrls.size());
        for (String u : imageUrls) {
            resolved.add(com.avaroom.app.data.remote.RetrofitClient.resolveMediaUrl(u));
        }
        return resolved;
    }
    public String getStatus() { return status; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public Float getAverageRating() { return averageRating; }
    public int getReviewCount() { return reviewCount; }
    public LandlordInfo getLandlord() { return landlord; }
    public String getCreatedAt() { return createdAt; }
    public String getGenderRequirement() { return genderRequirement; }
    public List<String> getLifestyleTags() { return lifestyleTags; }
    public RecommendationInfo getRecommendation() { return recommendation; }
    public void setRecommendation(RecommendationInfo recommendation) { this.recommendation = recommendation; }

    /**
     * Helper: Format giá tiền hiển thị "2.500.000 đ/tháng"
     */
    public String getFormattedPrice() {
        if (price <= 0) return "Liên hệ";
        java.text.NumberFormat fmt = java.text.NumberFormat.getNumberInstance(new java.util.Locale("vi", "VN"));
        return fmt.format(price) + " đ/tháng";
    }

    /**
     * Helper: Format diện tích "25 m²"
     */
    public String getFormattedArea() {
        if (area <= 0) return "N/A";
        return (area == Math.floor(area)) ? ((int) area) + " m²" : area + " m²";
    }

    /**
     * Helper: Lấy rating dạng string "4.5 ⭐" hoặc "Chưa có đánh giá"
     */
    public String getFormattedRating() {
        if (averageRating == null || averageRating <= 0) return "Chưa có đánh giá";
        return String.format(java.util.Locale.getDefault(), "%.1f ⭐ (%d)", averageRating, reviewCount);
    }

    // ── Nested class: Thông tin chủ trọ ───────────────────────────────────────

    public static class LandlordInfo implements Serializable {
        @SerializedName("id")
        private long id;

        @SerializedName("full_name")
        private String fullName;

        @SerializedName("avatar_url")
        private String avatarUrl;

        @SerializedName("phone_number")
        private String phoneNumber;

        @SerializedName("average_rating")
        private Float averageRating;

        @SerializedName("review_count")
        private int reviewCount;

        @SerializedName("is_verified")
        private boolean isVerified;

        public long getId() { return id; }
        public String getFullName() { return fullName; }
        public String getAvatarUrl() { return com.avaroom.app.data.remote.RetrofitClient.resolveMediaUrl(avatarUrl); }
        public String getPhoneNumber() { return phoneNumber; }
        public Float getAverageRating() { return averageRating; }
        public int getReviewCount() { return reviewCount; }
        public boolean isVerified() { return isVerified; }

        public String getFormattedRating() {
            if (averageRating == null || averageRating <= 0 || reviewCount <= 0) return "Chưa có đánh giá";
            return String.format(java.util.Locale.getDefault(), "%.1f ⭐ (%d)", averageRating, reviewCount);
        }
    }

    public static class RecommendationInfo implements Serializable {
        @SerializedName("match_score")
        private int matchScore;

        @SerializedName("distance_to_uni_km")
        private Double distanceToUniKm;

        @SerializedName("match_tags")
        private List<String> matchTags;

        @SerializedName("match_reason")
        private String matchReason;

        @SerializedName("ai_reason")
        private String aiReason;

        @SerializedName("gender_requirement")
        private String genderRequirement;

        public int getMatchScore() { return matchScore; }
        public Double getDistanceToUniKm() { return distanceToUniKm; }
        public List<String> getMatchTags() { return matchTags; }
        public String getMatchReason() {
            return matchReason != null && !matchReason.isEmpty() ? matchReason : aiReason;
        }
        public String getGenderRequirement() { return genderRequirement; }
    }

    // ── Nested class: Phân trang ──────────────────────────────────────────────

    public static class PaginationInfo implements Serializable {
        @SerializedName("total")
        private int total;

        @SerializedName("page")
        private int page;

        @SerializedName("limit")
        private int limit;

        @SerializedName("total_pages")
        private int totalPages;

        public int getTotal() { return total; }
        public int getPage() { return page; }
        public int getLimit() { return limit; }
        public int getTotalPages() { return totalPages; }
    }

    // ── Wrapper response (data chứa rooms + pagination) ───────────────────────

    public static class RoomsData implements Serializable {
        @SerializedName("rooms")
        private List<RoomResponse> rooms;

        @SerializedName("pagination")
        private PaginationInfo pagination;

        public List<RoomResponse> getRooms() { return rooms; }
        public PaginationInfo getPagination() { return pagination; }
    }
}

