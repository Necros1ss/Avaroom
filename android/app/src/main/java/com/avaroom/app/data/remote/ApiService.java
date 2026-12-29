package com.avaroom.app.data.remote;

import com.avaroom.app.data.model.request.ForgotPasswordRequest;
import com.avaroom.app.data.model.request.LoginRequest;
import com.avaroom.app.data.model.request.RegisterRequest;
import com.avaroom.app.data.model.request.ResetPasswordRequest;
import com.avaroom.app.data.model.request.VerifyOtpRequest;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.AppointmentResponse;
import com.avaroom.app.data.model.response.AuthResponse;
import com.avaroom.app.data.model.response.DeleteNotificationData;
import com.avaroom.app.data.model.response.EkycResponse;
import com.avaroom.app.data.model.response.LandlordProfileResponse;
import com.avaroom.app.data.model.response.NotificationItem;
import com.avaroom.app.data.model.response.NotificationsData;
import com.avaroom.app.data.model.response.ReadAllNotificationsData;
import com.avaroom.app.data.model.response.UnreadCountData;
import com.avaroom.app.data.model.response.VerifyOtpResponse;

import java.util.List;
import java.util.Map;

import okhttp3.MultipartBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.Multipart;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;

import com.avaroom.app.data.model.response.RoomResponse;
import com.avaroom.app.data.model.response.ReviewResponse;

public interface ApiService {

    // ==================== AUTH ENDPOINTS (from main) ====================
    @POST("api/auth/register")
    Call<ApiResponse<Object>> register(@Body RegisterRequest request);

    @POST("api/auth/login")
    Call<ApiResponse<AuthResponse>> login(@Body LoginRequest request);

    @POST("api/auth/forgot-password")
    Call<ApiResponse<Object>> forgotPassword(@Body ForgotPasswordRequest request);

    @POST("api/auth/resend-otp")
    Call<ApiResponse<Object>> resendOtp(@Body Map<String, String> body);

    @POST("api/auth/verify-otp")
    Call<ApiResponse<VerifyOtpResponse>> verifyOtp(@Body VerifyOtpRequest request);

    @POST("api/auth/reset-password")
    Call<ApiResponse<Object>> resetPassword(@Body ResetPasswordRequest request);

    @GET("api/auth/me")
    Call<ApiResponse<Map<String, Object>>> getMe(@Header("Authorization") String token);

    @DELETE("api/auth/me")
    Call<ApiResponse<Object>> deleteAccount(@Header("Authorization") String token);

    @POST("api/auth/refresh-token")
    Call<ApiResponse<AuthResponse.TokenData>> refreshToken(@Body Map<String, String> body);

    @POST("api/auth/logout")
    Call<ApiResponse<Object>> logout(@Header("Authorization") String token, @Body Map<String, String> body);

    /** Đổi mật khẩu cho người dùng đã đăng nhập */
    @PUT("api/auth/change-password")
    Call<ApiResponse<Object>> changePassword(
            @Header("Authorization") String token,
            @Body Map<String, String> body
    );

    @GET("api/student/saved-rooms")
    Call<ApiResponse<List<RoomResponse>>> getSavedRooms(
            @Header("Authorization") String token,
            @Query("page") int page,
            @Query("limit") int limit
    );

    @GET("api/student/saved-rooms/check/{roomId}")
    Call<Map<String, Object>> checkRoomSaved(
            @Header("Authorization") String token,
            @Path("roomId") long roomId
    );
    /** Lưu phòng trọ */
    @POST("api/student/saved-rooms/{roomId}")
    Call<ApiResponse<Object>> saveRoom(
            @Header("Authorization") String token,
            @Path("roomId") long roomId
    );
    /** Bỏ lưu phòng trọ */
    @DELETE("api/student/saved-rooms/{roomId}")
    Call<ApiResponse<Object>> removeSavedRoom(
            @Header("Authorization") String token,
            @Path("roomId") long roomId
    );

    /** Cập nhật hồ sơ sinh viên */
    @PUT("api/student/profile")
    Call<ApiResponse<Map<String, Object>>> updateStudentProfile(
            @Header("Authorization") String token,
            @Body Map<String, Object> body
    );

    /** Xác thực thẻ sinh viên qua Backend eKYC */
    @Multipart
    @POST("api/student/ekyc")
    Call<ApiResponse<Map<String, Object>>> uploadStudentEkyc(
            @Header("Authorization") String token,
            @Part MultipartBody.Part card
    );

    /** Danh sách trường đại học */
    @GET("api/universities")
    Call<ApiResponse<List<Map<String, Object>>>> getUniversities(@Query("keyword") String keyword);

    /** Gợi ý phòng bằng AI cho sinh viên */
    @GET("api/recommendations/rooms")
    Call<ApiResponse<Map<String, Object>>> getRecommendedRooms(
            @Header("Authorization") String token,
            @Query("limit") int limit
    );

    /** Lấy và cập nhật nhu cầu tìm phòng cho AI Gợi ý */
    @GET("api/student/preferences")
    Call<ApiResponse<Map<String, Object>>> getStudentPreferences(@Header("Authorization") String token);

    @PUT("api/student/preferences")
    Call<ApiResponse<Map<String, Object>>> updateStudentPreferences(
            @Header("Authorization") String token,
            @Body Map<String, Object> body
    );

    // ==================== ROOMMATE POSTS ====================
    @GET("api/student/roommate-posts")
    Call<ApiResponse<List<com.avaroom.app.data.model.response.RoommatePost>>> getRoommatePosts(
            @Header("Authorization") String token,
            @Query("search") String search,
            @Query("gender") String gender,
            @Query("max_price") Long maxPrice
    );

    @GET("api/student/roommate-posts/by-room/{roomId}")
    Call<ApiResponse<com.avaroom.app.data.model.response.RoommatePost>> getMyRoommatePostByRoom(
            @Header("Authorization") String token,
            @Path("roomId") long roomId
    );

    @POST("api/student/roommate-posts")
    Call<ApiResponse<com.avaroom.app.data.model.response.RoommatePost>> createRoommatePost(
            @Header("Authorization") String token,
            @Body com.avaroom.app.data.model.response.RoommatePost body
    );

    @PUT("api/student/roommate-posts/{id}")
    Call<ApiResponse<com.avaroom.app.data.model.response.RoommatePost>> updateRoommatePost(
            @Header("Authorization") String token,
            @Path("id") long postId,
            @Body com.avaroom.app.data.model.response.RoommatePost body
    );

    @PATCH("api/student/roommate-posts/{id}/status")
    Call<ApiResponse<com.avaroom.app.data.model.response.RoommatePost>> updateRoommatePostStatus(
            @Header("Authorization") String token,
            @Path("id") long postId,
            @Body Map<String, String> body
    );

    // ==================== STUDENT APPOINTMENTS ====================
    /** Kiểm tra xem sinh viên đã đặt lịch xem phòng này chưa */
    @GET("api/student/appointments/check/{roomId}")
    Call<Map<String, Object>> checkStudentRoomAppointment(
            @Header("Authorization") String token,
            @Path("roomId") long roomId
    );

    /** Lấy danh sách khung giờ đã có người đặt trong ngày */
    @GET("api/student/appointments/occupied-slots")
    Call<com.avaroom.app.data.model.response.AppointmentResponse.OccupiedSlotsData> getOccupiedSlots(
            @Header("Authorization") String token,
            @Query("roomId") long roomId,
            @Query("date") String date
    );

    /** Sinh viên tạo lịch hẹn xem phòng */
    @POST("api/student/appointments")
    Call<ApiResponse<com.avaroom.app.data.model.response.AppointmentResponse>> createAppointment(
            @Header("Authorization") String token,
            @Body com.avaroom.app.data.model.request.CreateAppointmentRequest request
    );

    /** Sinh viên lấy danh sách lịch hẹn của mình */
    @GET("api/student/appointments")
    Call<com.avaroom.app.data.model.response.AppointmentResponse.AppointmentsListData> getStudentAppointments(
            @Header("Authorization") String token,
            @Query("status") String status,
            @Query("page") int page,
            @Query("limit") int limit
    );

    /** Chi tiết lịch hẹn */
    @GET("api/student/appointments/{id}")
    Call<ApiResponse<com.avaroom.app.data.model.response.AppointmentResponse>> getStudentAppointmentDetail(
            @Header("Authorization") String token,
            @Path("id") long id
    );

    /** Hủy lịch hẹn */
    @PATCH("api/student/appointments/{id}/cancel")
    Call<ApiResponse<Object>> cancelStudentAppointment(
            @Header("Authorization") String token,
            @Path("id") long id,
            @Body Map<String, String> body
    );

    /** Đổi ngày/giờ lịch hẹn */
    @PATCH("api/student/appointments/{id}/reschedule")
    Call<ApiResponse<Map<String, Object>>> rescheduleStudentAppointment(
            @Header("Authorization") String token,
            @Path("id") long id,
            @Body Map<String, String> body
    );

    // ==================== LANDLORD ENDPOINTS ====================
    // Public Landlord Profile (cho sinh viên xem)
    @GET("api/landlord/public/{id}")
    Call<ApiResponse<Map<String, Object>>> getPublicLandlordProfile(@Path("id") long landlordId);

    // Landlord Profile
    @GET("api/landlord/profile")
    Call<ApiResponse<LandlordProfileResponse>> getLandlordProfile(@Header("Authorization") String token);

    @PUT("api/landlord/profile")
    Call<ApiResponse<Map<String, Object>>> updateLandlordProfile(@Header("Authorization") String token, @Body Map<String, Object> body);

    // Landlord Stats
    @GET("api/landlord/stats")
    Call<ApiResponse<Map<String, Object>>> getLandlordStats(
            @Header("Authorization") String token,
            @Query("period") String period
    );

    @PATCH("api/landlord/appointments/{id}/reschedule")
    Call<ApiResponse<Map<String, Object>>> rescheduleLandlordAppointment(
            @Header("Authorization") String token,
            @Path("id") long id,
            @Body Map<String, String> body
    );

    // Landlord Appointments
    @GET("api/landlord/appointments")
    Call<ApiResponse<List<AppointmentResponse>>> getLandlordAppointments(
            @Header("Authorization") String token,
            @Query("page") int page,
            @Query("limit") int limit
    );

    @GET("api/landlord/appointments/{id}")
    Call<ApiResponse<AppointmentResponse>> getLandlordAppointmentDetail(@Header("Authorization") String token, @Path("id") long id);

    @PATCH("api/landlord/appointments/{id}/confirm")
    Call<ApiResponse<Map<String, Object>>> confirmAppointment(@Header("Authorization") String token, @Path("id") long id);

    @PATCH("api/landlord/appointments/{id}/reject")
    Call<ApiResponse<Map<String, Object>>> rejectAppointment(@Header("Authorization") String token, @Path("id") long id, @Body Map<String, String> body);

    @PATCH("api/landlord/appointments/{id}/complete")
    Call<ApiResponse<Map<String, Object>>> completeAppointment(@Header("Authorization") String token, @Path("id") long id);

    @PATCH("api/landlord/appointments/{id}/mark-rented")
    Call<ApiResponse<Map<String, Object>>> markAppointmentRented(@Header("Authorization") String token, @Path("id") long id);

    @GET("api/student/rented-rooms")
    Call<ApiResponse<List<com.avaroom.app.data.model.response.AppointmentResponse.AppointmentRoom>>> getStudentRentedRooms(
            @Header("Authorization") String token
    );

    @Multipart
    @POST("api/landlord/ekyc")
    Call<ApiResponse<EkycResponse.EkycData>> uploadLandlordEkyc(
            @Header("Authorization") String token,
            @Part MultipartBody.Part frontImage,
            @Part MultipartBody.Part backImage
    );

    // ==================== CHAT ENDPOINTS ====================
    @POST("api/chat/conversations")
    Call<ApiResponse<Map<String, Object>>> createOrGetConversation(
            @Header("Authorization") String token,
            @Body Map<String, Object> body
    );

    @GET("api/chat/conversations")
    Call<ApiResponse<Map<String, Object>>> getConversations(
            @Header("Authorization") String token,
            @Query("page") int page,
            @Query("limit") int limit
    );

    @GET("api/chat/conversations/{conversationId}")
    Call<ApiResponse<Map<String, Object>>> getConversationDetail(
            @Header("Authorization") String token,
            @Path("conversationId") long conversationId
    );

    @GET("api/chat/conversations/{conversationId}/messages")
    Call<ApiResponse<Map<String, Object>>> getMessages(
            @Header("Authorization") String token,
            @Path("conversationId") long conversationId,
            @Query("page") int page,
            @Query("limit") int limit
    );

    @POST("api/chat/conversations/{conversationId}/messages")
    Call<ApiResponse<Map<String, Object>>> sendMessage(
            @Header("Authorization") String token,
            @Path("conversationId") long conversationId,
            @Body Map<String, String> body
    );

    @Multipart
    @POST("api/chat/upload-media")
    Call<ApiResponse<Map<String, Object>>> uploadChatMedia(
            @Header("Authorization") String token,
            @Part MultipartBody.Part file
    );

    @PATCH("api/chat/conversations/{conversationId}/read")
    Call<ApiResponse<Map<String, Object>>> markMessagesAsRead(
            @Header("Authorization") String token,
            @Path("conversationId") long conversationId
    );

    @GET("api/chat/unread-count")
    Call<ApiResponse<Map<String, Object>>> getUnreadCount(@Header("Authorization") String token);

    // ==================== NOTIFICATIONS ENDPOINTS ====================
    @POST("api/notifications/device-token")
    Call<ApiResponse<Object>> registerDeviceToken(
            @Header("Authorization") String token,
            @Body Map<String, String> body
    );

    // ==================== ROOM ENDPOINTS ====================

    /**
     * Lấy danh sách phòng trọ AVAILABLE (public, không cần token)
     * Query: page, limit, district, min_price, max_price, room_type, keyword
     * has_wifi, has_ac, has_parking, has_private_bathroom, has_kitchen, has_security
     */
    @GET("api/rooms")
    Call<ApiResponse<RoomResponse.RoomsData>> getRooms(
            @retrofit2.http.QueryMap Map<String, String> filters
    );

    /** Lấy ghim phòng gọn nhẹ cho Map View theo viewport/filter */
    @GET("api/rooms/map")
    Call<ApiResponse<RoomResponse.RoomsData>> getRoomsOnMap(
            @retrofit2.http.QueryMap Map<String, String> filters
    );

    /** Chi tiết một phòng trọ theo ID (gửi kèm token nếu đã đăng nhập để ghi lịch sử xem) */
    @GET("api/rooms/{id}")
    Call<ApiResponse<RoomResponse>> getRoomById(
            @Header("Authorization") @androidx.annotation.Nullable String token,
            @Path("id") long id
    );

    /** So sánh 2 phòng trọ kèm điểm đánh giá tổng của chủ trọ */
    @GET("api/rooms/compare")
    Call<ApiResponse<RoomResponse.RoomsData>> compareRooms(
            @Query("ids") String ids,
            @Query("lat") Double lat,
            @Query("lng") Double lng
    );

    /** Danh sách đánh giá công khai của phòng (kèm cờ can_review nếu đã đăng nhập) */
    @GET("api/rooms/{id}/reviews")
    Call<ApiResponse<ReviewResponse.ReviewsData>> getRoomReviews(
            @Header("Authorization") String token,
            @Path("id") long roomId
    );

    /** Sinh viên gửi đánh giá sao và bình luận */
    @POST("api/student/reviews")
    Call<ApiResponse<ReviewResponse>> createRoomReview(
            @Header("Authorization") String token,
            @Body Map<String, Object> body
    );

    /** Chủ trọ lấy đánh giá của các phòng mình sở hữu */
    @GET("api/landlord/reviews")
    Call<ApiResponse<ReviewResponse.ReviewsData>> getLandlordReviews(
            @Header("Authorization") String token
    );

    /** Chủ trọ phản hồi hoặc cập nhật phản hồi */
    @PATCH("api/landlord/reviews/{id}/reply")
    Call<ApiResponse<ReviewResponse>> replyToRoomReview(
            @Header("Authorization") String token,
            @Path("id") long reviewId,
            @Body Map<String, String> body
    );

    /** Chủ trọ upload ảnh phòng trọ */
    @Multipart
    @POST("api/rooms/upload-images")
    Call<ApiResponse<Map<String, Object>>> uploadRoomImages(
            @Header("Authorization") String token,
            @Part List<MultipartBody.Part> images
    );

    /** Chủ trọ tạo bài đăng phòng mới */
    @POST("api/rooms")
    Call<ApiResponse<RoomResponse>> createRoom(
            @Header("Authorization") String token,
            @Body Map<String, Object> body
    );

    /** Chủ trọ cập nhật bài đăng phòng */
    @PUT("api/rooms/{id}")
    Call<ApiResponse<RoomResponse>> updateRoom(
            @Header("Authorization") String token,
            @Path("id") long id,
            @Body Map<String, Object> body
    );

    /** Chủ trọ xóa bài đăng phòng */
    @DELETE("api/rooms/{id}")
    Call<ApiResponse<Object>> deleteRoom(
            @Header("Authorization") String token,
            @Path("id") long id
    );

    /** Chủ trọ lấy danh sách phòng của mình */
    @GET("api/rooms/landlord/my-rooms")
    Call<ApiResponse<List<RoomResponse>>> getMyRooms(@Header("Authorization") String token);

    // ==================== NOTIFICATION ENDPOINTS ====================

    @GET("api/notifications")
    Call<ApiResponse<NotificationsData>> getNotifications(
            @Header("Authorization") String token,
            @Query("page") int page,
            @Query("limit") int limit,
            @Query("is_read") Boolean isRead,
            @Query("type") String type
    );

    @GET("api/notifications/unread-count")
    Call<ApiResponse<UnreadCountData>> getUnreadNotificationCount(
            @Header("Authorization") String token
    );

    @PATCH("api/notifications/{id}/read")
    Call<ApiResponse<NotificationItem>> markNotificationAsRead(
            @Header("Authorization") String token,
            @Path("id") long id
    );

    @PATCH("api/notifications/read-all")
    Call<ApiResponse<ReadAllNotificationsData>> markAllNotificationsAsRead(
            @Header("Authorization") String token
    );

    @DELETE("api/notifications/{id}")
    Call<ApiResponse<DeleteNotificationData>> deleteNotification(
            @Header("Authorization") String token,
            @Path("id") long id
    );

    @POST("api/reports")
    Call<ApiResponse<Map<String, Object>>> createReport(
            @Header("Authorization") String token,
            @Body Map<String, Object> body
    );
}
