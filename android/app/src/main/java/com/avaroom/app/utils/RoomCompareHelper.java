package com.avaroom.app.utils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.avaroom.app.data.model.response.RoomResponse;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure helper cho logic so sánh 2 phòng trọ (giá, diện tích, tiện ích động, đánh giá & rate sao chủ trọ).
 */
public final class RoomCompareHelper {

    private static final String[] CORE_AMENITIES = {
            "WiFi", "Điều hòa", "Giữ xe", "WC riêng", "Bếp nấu", "An ninh"
    };

    private RoomCompareHelper() {}

    public static long pricePerSqm(@Nullable RoomResponse room) {
        if (room == null || room.getPrice() <= 0 || room.getArea() <= 0f) return 0L;
        return Math.round(room.getPrice() / (double) room.getArea());
    }

    /** Chi phí cố định hàng tháng = Giá thuê + Internet + Gửi xe (không cộng điện/nước tính theo công tơ). */
    public static long fixedMonthlyCost(@Nullable RoomResponse room) {
        if (room == null || room.getPrice() <= 0) return 0L;
        long total = room.getPrice();
        if (room.getInternetCost() != null && room.getInternetCost() > 0) total += room.getInternetCost();
        if (room.getParkingFee() != null && room.getParkingFee() > 0) total += room.getParkingFee();
        return total;
    }

    /** Hợp nhất danh sách tiện ích động từ DB của 2 phòng cùng nhóm tiện ích cốt lõi (không trùng lặp). */
    @NonNull
    public static List<String> mergedAmenityLabels(@Nullable RoomResponse a, @Nullable RoomResponse b) {
        Map<String, String> unique = new LinkedHashMap<>();
        addAmenityList(unique, a != null ? a.getAmenities() : null);
        addAmenityList(unique, b != null ? b.getAmenities() : null);
        for (String core : CORE_AMENITIES) {
            String key = normalizeKey(core);
            if (!unique.containsKey(key)) {
                unique.put(key, core);
            }
        }
        return new ArrayList<>(unique.values());
    }

    private static void addAmenityList(Map<String, String> target, @Nullable List<String> list) {
        if (list == null) return;
        for (String item : list) {
            if (item == null) continue;
            String trimmed = item.trim();
            if (trimmed.isEmpty()) continue;
            String key = normalizeKey(trimmed);
            if (!target.containsKey(key)) {
                target.put(key, trimmed);
            }
        }
    }

    public static boolean hasAmenity(@Nullable RoomResponse room, @NonNull String label) {
        if (room == null) return false;
        String key = normalizeKey(label);
        if (room.getAmenities() != null) {
            for (String a : room.getAmenities()) {
                if (a != null && normalizeKey(a).equals(key)) return true;
            }
        }
        if (key.contains("wifi") || key.contains("internet")) return room.isHasWifi();
        if (key.contains("điều hòa") || key.contains("máy lạnh")) return room.isHasAc();
        if (key.contains("giữ xe") || key.contains("để xe")) return room.isHasParking();
        if (key.contains("wc") || key.contains("vệ sinh")) return room.isHasPrivateBathroom();
        if (key.contains("bếp") || key.contains("nấu")) return room.isHasKitchen();
        if (key.contains("an ninh") || key.contains("camera")) return room.isHasSecurity();
        return false;
    }

    public static int amenityScore(@Nullable RoomResponse room, @NonNull List<String> labels) {
        int count = 0;
        for (String label : labels) {
            if (hasAmenity(room, label)) count++;
        }
        return count;
    }

    /** Trả về -1 nếu A tốt hơn (nhỏ hơn), 1 nếu B tốt hơn, 0 nếu bằng nhau hoặc thiếu dữ liệu. */
    public static int compareLowerBetter(double a, double b) {
        if (a <= 0 || b <= 0 || Math.abs(a - b) < 1e-6) return 0;
        return a < b ? -1 : 1;
    }

    /** Trả về -1 nếu A tốt hơn (lớn hơn), 1 nếu B tốt hơn, 0 nếu bằng nhau hoặc thiếu dữ liệu. */
    public static int compareHigherBetter(double a, double b) {
        if (a <= 0 || b <= 0 || Math.abs(a - b) < 1e-6) return 0;
        return a > b ? -1 : 1;
    }

    /**
     * Chỉ so sánh highlight rate sao khi CẢ 2 đều có ít nhất 1 đánh giá (reviewCount > 0),
     * tránh tô xanh phòng 2.0 ⭐ là "tốt hơn" phòng mới chưa có đánh giá.
     */
    public static int compareRatings(@Nullable Float ratingA, int countA, @Nullable Float ratingB, int countB) {
        if (countA <= 0 || countB <= 0 || ratingA == null || ratingB == null) return 0;
        return compareHigherBetter(ratingA, ratingB);
    }

    public static boolean isRented(@Nullable RoomResponse room) {
        return room != null && "RENTED".equalsIgnoreCase(room.getStatus());
    }

    public static String formatVnd(long amount) {
        return NumberFormat.getNumberInstance(new Locale("vi", "VN")).format(amount) + " đ";
    }

    public static String formatOptionalFee(@Nullable Long amount, String unit) {
        if (amount == null) return "Chưa cập nhật";
        if (amount == 0L) return "Miễn phí";
        return NumberFormat.getNumberInstance(new Locale("vi", "VN")).format(amount) + " " + unit;
    }

    public static String formatRoomType(@Nullable String roomType) {
        if (roomType == null) return "Phòng trọ";
        switch (roomType) {
            case "MINI_APARTMENT": return "Chung cư mini";
            case "PRIVATE_ROOM": return "Phòng trọ riêng";
            case "WHOLE_HOUSE": return "Nhà nguyên căn";
            case "DORMITORY": return "Ký túc xá";
            case "SHARED_ROOM": return "Phòng ở ghép";
            default: return roomType;
        }
    }

    private static String normalizeKey(String s) {
        return s.trim().toLowerCase(Locale.ROOT);
    }
}
