package com.avaroom.app.utils;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.RetrofitClient;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class RoomActionHelper {

    private RoomActionHelper() {}

    /** Parse numeric ID an toàn từ JSON Number hoặc String (PostgreSQL BIGINT thường trả String). */
    public static long parseLongId(@Nullable Object raw) {
        if (raw instanceof Number) {
            return ((Number) raw).longValue();
        }
        if (raw instanceof String) {
            String trimmed = ((String) raw).trim();
            if (trimmed.isEmpty()) return -1L;
            try {
                return Long.parseLong(trimmed);
            } catch (NumberFormatException e) {
                try {
                    return (long) Double.parseDouble(trimmed);
                } catch (NumberFormatException ignored) {
                    return -1L;
                }
            }
        }
        return -1L;
    }

    /** Parse số nguyên an toàn từ JSON Number hoặc String, trả 0 nếu không hợp lệ. */
    public static int parseIntValue(@Nullable Object raw) {
        long val = parseLongId(raw);
        return val > 0 ? (int) Math.min(val, Integer.MAX_VALUE) : 0;
    }

    /** Chuyển danh sách tin nhắn từ API (mới nhất trước) sang thứ tự thời gian tăng dần để hiển thị từ trên xuống dưới. */
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> toChronologicalMessages(@Nullable Object rawMessages) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (rawMessages instanceof List) {
            for (Object item : (List<?>) rawMessages) {
                if (item instanceof Map) {
                    result.add((Map<String, Object>) item);
                }
            }
            Collections.reverse(result);
        }
        return result;
    }

    /** Chuyển timestamp ISO-8601 (thường là UTC từ PostgreSQL/Sequelize) sang giờ địa phương HH:mm. */
    public static String formatIsoTimeToLocal(@Nullable Object raw) {
        if (raw == null) return "";
        String text = String.valueOf(raw).trim();
        if (text.isEmpty() || "null".equalsIgnoreCase(text)) return "";

        // Chuẩn hóa phần thập phân mili-giây về tối đa 3 chữ số để SimpleDateFormat không cộng nhầm microsecond
        String normalized = text.replaceAll("(\\.\\d{3})\\d+", "$1");

        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd'T'HH:mm:ss.SSSX",
                "yyyy-MM-dd'T'HH:mm:ssX",
                "yyyy-MM-dd'T'HH:mm:ss.SSS",
                "yyyy-MM-dd'T'HH:mm:ss",
                "yyyy-MM-dd HH:mm:ss"
        };
        for (String pattern : patterns) {
            try {
                SimpleDateFormat parser = new SimpleDateFormat(pattern, Locale.US);
                if (!pattern.endsWith("X")) {
                    parser.setTimeZone(TimeZone.getTimeZone("UTC"));
                }
                Date parsed = parser.parse(normalized);
                if (parsed != null) {
                    SimpleDateFormat out = new SimpleDateFormat("HH:mm", Locale.getDefault());
                    return out.format(parsed);
                }
            } catch (Exception ignored) {}
        }
        if (normalized.length() >= 16 && normalized.charAt(13) == ':') {
            return normalized.substring(11, 16);
        }
        return "";
    }

    /** Mở màn hình chat từ một item hội thoại, hỗ trợ cả ID dạng Number hoặc String và tránh crash khi bấm nhanh nhiều lần. */
    @SuppressWarnings("unchecked")
    public static void openConversation(@NonNull Fragment fragment,
                                        @Nullable Map<String, Object> conv,
                                        int actionId,
                                        @NonNull String defaultPartnerName) {
        if (!fragment.isAdded() || fragment.getView() == null || conv == null) return;
        long id = parseLongId(conv.get("id"));
        if (id <= 0) {
            Toast.makeText(fragment.requireContext(), "Không thể mở cuộc hội thoại này", Toast.LENGTH_SHORT).show();
            return;
        }

        Map<String, Object> partner = conv.get("partner") instanceof Map ? (Map<String, Object>) conv.get("partner") : null;
        Map<String, Object> room = conv.get("room") instanceof Map ? (Map<String, Object>) conv.get("room") : null;

        Bundle args = new Bundle();
        args.putLong("conversation_id", id);
        args.putString("partner_name", partner != null && partner.get("full_name") != null
                ? String.valueOf(partner.get("full_name")) : defaultPartnerName);
        args.putString("partner_phone", partner != null && partner.get("phone_number") != null
                ? String.valueOf(partner.get("phone_number")) : "");
        args.putString("room_title", room != null && room.get("title") != null
                ? String.valueOf(room.get("title")) : "");

        NavController nav = Navigation.findNavController(fragment.requireView());
        if (nav.getCurrentDestination() != null && nav.getCurrentDestination().getAction(actionId) != null) {
            nav.navigate(actionId, args);
        }
    }

    /** Tạo/lấy hội thoại với chủ trọ và điều hướng sang màn hình Chat. */
    public static void openChatWithLandlord(@NonNull Fragment fragment,
                                            long landlordId,
                                            long roomId,
                                            @Nullable String partnerName,
                                            @Nullable String roomTitle,
                                            int actionId) {
        if (!fragment.isAdded() || fragment.getView() == null) return;
        String token = TokenManager.getToken(fragment.requireContext());
        if (token == null || token.isEmpty()) {
            Toast.makeText(fragment.requireContext(), "Vui lòng đăng nhập để nhắn tin", Toast.LENGTH_SHORT).show();
            return;
        }
        if (landlordId <= 0) {
            Toast.makeText(fragment.requireContext(), "Không tìm thấy thông tin chủ trọ", Toast.LENGTH_SHORT).show();
            return;
        }

        java.util.Map<String, Object> body = new java.util.HashMap<>();
        body.put("landlord_id", landlordId);
        if (roomId > 0) body.put("room_id", roomId);

        RetrofitClient.getApiService().createOrGetConversation(token, body)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!fragment.isAdded() || fragment.getView() == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            Map<String, Object> convData = response.body().getData();
                            long convId = parseLongId(convData.get("id"));
                            if (convId <= 0) return;
                            Object partnerObj = convData.get("partner");
                            Map<?, ?> partnerMap = partnerObj instanceof Map ? (Map<?, ?>) partnerObj : null;
                            String partnerPhone = partnerMap != null && partnerMap.get("phone_number") != null
                                    ? String.valueOf(partnerMap.get("phone_number")) : "";
                            Bundle args = new Bundle();
                            args.putLong("conversation_id", convId);
                            args.putString("partner_name", partnerName != null && !partnerName.isEmpty() ? partnerName : "Chủ trọ");
                            args.putString("partner_phone", partnerPhone);
                            populateRoomArgs(args, convData.get("room"), roomId, roomTitle);
                            NavController nav = Navigation.findNavController(fragment.requireView());
                            if (nav.getCurrentDestination() != null && nav.getCurrentDestination().getAction(actionId) != null) {
                                nav.navigate(actionId, args);
                            }
                        } else {
                            Toast.makeText(fragment.requireContext(), "Không thể mở hội thoại (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!fragment.isAdded()) return;
                        Toast.makeText(fragment.requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    /** Chủ trọ tạo/lấy hội thoại với sinh viên và điều hướng sang LandlordChatFragment với conversation_id thật. */
    public static void openChatWithStudent(@NonNull Fragment fragment,
                                           long studentId,
                                           long roomId,
                                           @Nullable String partnerName,
                                           @Nullable String fallbackPhone,
                                           @Nullable String roomTitle,
                                           int actionOrDestinationId) {
        if (!fragment.isAdded() || fragment.getView() == null) return;
        String token = TokenManager.getToken(fragment.requireContext());
        if (token == null || token.isEmpty()) {
            Toast.makeText(fragment.requireContext(), "Vui lòng đăng nhập để nhắn tin", Toast.LENGTH_SHORT).show();
            return;
        }
        if (studentId <= 0) {
            Toast.makeText(fragment.requireContext(), "Không tìm thấy thông tin sinh viên", Toast.LENGTH_SHORT).show();
            return;
        }

        java.util.Map<String, Object> body = new java.util.HashMap<>();
        body.put("student_id", studentId);
        if (roomId > 0) body.put("room_id", roomId);

        RetrofitClient.getApiService().createOrGetConversation(token, body)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!fragment.isAdded() || fragment.getView() == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            Map<String, Object> convData = response.body().getData();
                            long convId = parseLongId(convData.get("id"));
                            if (convId <= 0) {
                                Toast.makeText(fragment.requireContext(), "Không thể mở cuộc hội thoại này", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            Object partnerObj = convData.get("partner");
                            Map<?, ?> partnerMap = partnerObj instanceof Map ? (Map<?, ?>) partnerObj : null;
                            String apiPhone = partnerMap != null && partnerMap.get("phone_number") != null
                                    ? String.valueOf(partnerMap.get("phone_number")) : "";
                            String resolvedPhone = !apiPhone.trim().isEmpty() ? apiPhone.trim()
                                    : (fallbackPhone != null ? fallbackPhone.trim() : "");
                            String apiName = partnerMap != null && partnerMap.get("full_name") != null
                                    ? String.valueOf(partnerMap.get("full_name")) : "";
                            String resolvedName = !apiName.trim().isEmpty() ? apiName.trim()
                                    : (partnerName != null && !partnerName.trim().isEmpty() ? partnerName.trim() : "Sinh viên");

                            Bundle args = new Bundle();
                            args.putLong("conversation_id", convId);
                            args.putString("partner_name", resolvedName);
                            args.putString("partner_phone", resolvedPhone);
                            populateRoomArgs(args, convData.get("room"), roomId, roomTitle);

                            NavController nav = Navigation.findNavController(fragment.requireView());
                            if (nav.getCurrentDestination() != null
                                    && (nav.getCurrentDestination().getAction(actionOrDestinationId) != null
                                    || nav.getGraph().findNode(actionOrDestinationId) != null)) {
                                nav.navigate(actionOrDestinationId, args);
                            }
                        } else {
                            Toast.makeText(fragment.requireContext(), "Không thể mở hội thoại (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!fragment.isAdded()) return;
                        Toast.makeText(fragment.requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private static void populateRoomArgs(@NonNull Bundle args,
                                         @Nullable Object roomObj,
                                         long fallbackRoomId,
                                         @Nullable String fallbackRoomTitle) {
        Map<?, ?> roomMap = roomObj instanceof Map ? (Map<?, ?>) roomObj : null;
        long rId = roomMap != null ? parseLongId(roomMap.get("id")) : -1L;
        if (rId <= 0) rId = fallbackRoomId;
        if (rId > 0) args.putLong("room_id", rId);

        String title = roomMap != null && roomMap.get("title") != null
                ? String.valueOf(roomMap.get("title")).trim() : "";
        if (title.isEmpty() && fallbackRoomTitle != null) title = fallbackRoomTitle.trim();
        args.putString("room_title", title);

        if (roomMap != null) {
            Object rawPrice = roomMap.get("price");
            if (rawPrice instanceof Number && ((Number) rawPrice).longValue() > 0) {
                String formatted = java.text.NumberFormat.getNumberInstance(new java.util.Locale("vi", "VN"))
                        .format(((Number) rawPrice).longValue());
                args.putString("room_price", formatted + " đ/tháng");
            }
            Object rawStatus = roomMap.get("room_status") != null ? roomMap.get("room_status") : roomMap.get("status");
            if (rawStatus != null) {
                args.putString("room_status", String.valueOf(rawStatus));
            }
            if (roomMap.get("thumbnail_url") != null) {
                args.putString("room_thumbnail", String.valueOf(roomMap.get("thumbnail_url")));
            }
        }
    }

    /** Mở Google Maps chỉ đường theo tọa độ hoặc địa chỉ, fallback sang trình duyệt web nếu máy không cài Maps. */
    public static void openGoogleMapsDirections(@NonNull Context context,
                                                @Nullable Double lat,
                                                @Nullable Double lng,
                                                @Nullable String address) {
        String cleanAddr = address != null ? address.trim() : "";
        boolean hasCoords = lat != null && lng != null && (Math.abs(lat) > 0.0001 || Math.abs(lng) > 0.0001);

        Uri geoUri;
        String webUrl;
        if (hasCoords) {
            String coord = String.format(Locale.US, "%f,%f", lat, lng);
            String query = cleanAddr.isEmpty() ? coord : coord + "(" + Uri.encode(cleanAddr) + ")";
            geoUri = Uri.parse("geo:" + coord + "?q=" + query);
            webUrl = "https://www.google.com/maps/search/?api=1&query=" + Uri.encode(coord);
        } else if (!cleanAddr.isEmpty()) {
            String encoded = Uri.encode(cleanAddr);
            geoUri = Uri.parse("geo:0,0?q=" + encoded);
            webUrl = "https://www.google.com/maps/search/?api=1&query=" + encoded;
        } else {
            Toast.makeText(context, "Chưa có địa chỉ phòng trọ", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, geoUri));
        } catch (ActivityNotFoundException e) {
            try {
                context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)));
            } catch (ActivityNotFoundException ex) {
                Toast.makeText(context, "Không tìm thấy ứng dụng bản đồ hoặc trình duyệt", Toast.LENGTH_SHORT).show();
            }
        }
    }

    /**
     * Tải danh sách ID phòng đã lưu để đồng bộ trạng thái tim trên Home / Search.
     */
    public static void loadSavedRoomIds(@NonNull Fragment fragment,
                                        @NonNull com.avaroom.app.ui.student.RoomCardAdapter adapter) {
        Context context = fragment.getContext();
        if (context == null || !fragment.isAdded()) return;

        String token = TokenManager.getToken(context);
        if (token == null || token.isEmpty()) return;

        RetrofitClient.getApiService().getSavedRooms(token, 1, 50)
                .enqueue(new Callback<ApiResponse<List<com.avaroom.app.data.model.response.RoomResponse>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<List<com.avaroom.app.data.model.response.RoomResponse>>> call,
                                           @NonNull Response<ApiResponse<List<com.avaroom.app.data.model.response.RoomResponse>>> response) {
                        if (!fragment.isAdded() || fragment.getView() == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                            java.util.Set<Long> savedIds = new java.util.HashSet<>();
                            for (com.avaroom.app.data.model.response.RoomResponse room : response.body().getData()) {
                                savedIds.add(room.getId());
                            }
                            adapter.setSavedRoomIds(savedIds);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<List<com.avaroom.app.data.model.response.RoomResponse>>> call,
                                          @NonNull Throwable t) {}
                });
    }

    /**
     * Gọi API lưu hoặc bỏ lưu phòng trọ, tự động hiển thị Toast thông báo và gọi callback an toàn khi Fragment còn active.
     */
    public static void toggleSaveRoom(@NonNull Fragment fragment, long roomId, boolean willSave, @Nullable Runnable onSuccess) {
        toggleSaveRoom(fragment, roomId, willSave, onSuccess, null);
    }

    public static void toggleSaveRoom(@NonNull Fragment fragment, long roomId, boolean willSave,
                                      @Nullable Runnable onSuccess, @Nullable Runnable onError) {
        Context context = fragment.getContext();
        if (context == null || !fragment.isAdded()) return;

        String token = TokenManager.getToken(context);
        if (token == null || token.isEmpty()) {
            Toast.makeText(context, "Vui lòng đăng nhập để thực hiện thao tác này", Toast.LENGTH_SHORT).show();
            if (onError != null) onError.run();
            return;
        }

        Call<ApiResponse<Object>> call = willSave
                ? RetrofitClient.getApiService().saveRoom(token, roomId)
                : RetrofitClient.getApiService().removeSavedRoom(token, roomId);

        call.enqueue(new Callback<ApiResponse<Object>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Object>> call, @NonNull Response<ApiResponse<Object>> response) {
                if (!fragment.isAdded() || fragment.getContext() == null) return;

                if (response.isSuccessful()) {
                    String msg = willSave ? "Đã lưu phòng thành công!" : "Đã bỏ lưu phòng!";
                    Toast.makeText(fragment.requireContext(), msg, Toast.LENGTH_SHORT).show();
                    if (onSuccess != null) {
                        onSuccess.run();
                    }
                } else {
                    Toast.makeText(fragment.requireContext(), "Thao tác không thành công", Toast.LENGTH_SHORT).show();
                    if (onError != null) onError.run();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Object>> call, @NonNull Throwable t) {
                if (!fragment.isAdded() || fragment.getContext() == null) return;
                Toast.makeText(fragment.requireContext(), "Lỗi kết nối mạng: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                if (onError != null) onError.run();
            }
        });
    }

    /** Cập nhật badge số tin nhắn chưa đọc trên thanh điều hướng dưới cùng. */
    public static void refreshUnreadChatBadge(@NonNull Context context, @Nullable TextView badgeView) {
        if (badgeView == null) return;
        String token = TokenManager.getToken(context);
        if (token == null || token.isEmpty()) {
            badgeView.setVisibility(View.GONE);
            return;
        }
        RetrofitClient.getApiService().getUnreadCount(token)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            Object raw = response.body().getData().get("unread_count");
                            int count = parseIntValue(raw);
                            if (count > 0) {
                                badgeView.setText(count > 99 ? "99+" : String.valueOf(count));
                                badgeView.setVisibility(View.VISIBLE);
                            } else {
                                badgeView.setVisibility(View.GONE);
                            }
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {}
                });
    }

    public static String extractErrorMessage(@Nullable retrofit2.Response<?> response, @NonNull String fallback) {
        if (response == null) return fallback;
        try {
            if (response.errorBody() != null) {
                String raw = response.errorBody().string();
                if (raw != null && !raw.trim().isEmpty()) {
                    com.google.gson.JsonObject json = com.google.gson.JsonParser.parseString(raw).getAsJsonObject();
                    String msg = json.has("message") && !json.get("message").isJsonNull()
                            ? json.get("message").getAsString() : "";
                    if (msg.trim().isEmpty() && json.has("error") && !json.get("error").isJsonNull()) {
                        msg = json.get("error").getAsString();
                    }
                    if (!msg.trim().isEmpty()) return msg.trim();
                }
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    @NonNull
    public static String formatRoomStatus(@Nullable String status) {
        if (status == null) return "Không rõ";
        switch (status.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "AVAILABLE":
                return "Còn phòng";
            case "RENTED":
                return "Đã cho thuê";
            case "HIDDEN":
                return "Đang ẩn";
            default:
                return status;
        }
    }

    @NonNull
    public static String formatRoomType(@Nullable String type) {
        if (type == null) return "Phòng trọ";
        switch (type.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "PRIVATE_ROOM":
                return "Phòng trọ riêng";
            case "MINI_APARTMENT":
                return "Chung cư mini";
            case "SHARED_ROOM":
                return "Ở ghép";
            case "DORMITORY":
                return "Ký túc xá";
            case "WHOLE_HOUSE":
                return "Nhà nguyên căn";
            default:
                return type;
        }
    }

    @NonNull
    public static String formatAppointmentStatus(@Nullable String status) {
        if (status == null) return "Không rõ";
        switch (status.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "PENDING":
                return "Chờ xác nhận";
            case "CONFIRMED":
                return "Đã xác nhận";
            case "COMPLETED":
                return "Đã hoàn thành";
            case "CANCELLED":
                return "Đã hủy";
            case "REJECTED":
                return "Từ chối";
            default:
                return status;
        }
    }

    @NonNull
    public static String formatShortTime(@Nullable String time) {
        if (time == null) return "";
        String t = time.trim();
        if (t.length() >= 8 && t.charAt(2) == ':' && t.charAt(5) == ':') {
            return t.substring(0, 5);
        }
        return t;
    }
}
