package com.avaroom.app.ui.student;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.RoommatePost;
import com.avaroom.app.data.remote.RetrofitClient;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Activity-scoped ViewModel kết nối trực tiếp Backend /api/student/roommate-posts.
 */
public class RoommatePostViewModel extends ViewModel {

    public interface ActionCallback {
        void onSuccess(@Nullable RoommatePost post);
        void onError(@NonNull String message);
    }

    private final Map<Long, RoommatePost> activePostByRoom = new HashMap<>();

    private final MutableLiveData<RoommatePost> currentRoomPost = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>(null);

    public LiveData<RoommatePost> getCurrentRoomPost() { return currentRoomPost; }
    public LiveData<Boolean> getLoading() { return loading; }
    public LiveData<String> getErrorMessage() { return errorMessage; }
    public void clearError() { errorMessage.setValue(null); }

    @Nullable
    public RoommatePost getCachedActivePost(long rentedRoomId) {
        return activePostByRoom.get(rentedRoomId);
    }

    /**
     * Tải bài đăng ACTIVE hiện có của phòng từ Backend.
     */
    public void fetchRoommatePostByRoom(@NonNull String token, long rentedRoomId, @Nullable ActionCallback callback) {
        loading.setValue(true);
        RetrofitClient.getApiService().getMyRoommatePostByRoom(token, rentedRoomId)
                .enqueue(new Callback<ApiResponse<RoommatePost>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<RoommatePost>> call,
                                           @NonNull Response<ApiResponse<RoommatePost>> response) {
                        loading.setValue(false);
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            RoommatePost post = response.body().getData();
                            if (post != null && post.isActive()) {
                                activePostByRoom.put(rentedRoomId, post);
                            } else {
                                activePostByRoom.remove(rentedRoomId);
                            }
                            currentRoomPost.setValue(post);
                            if (callback != null) callback.onSuccess(post);
                        } else {
                            String msg = extractError(response, "Không thể kiểm tra tin ở ghép");
                            errorMessage.setValue(msg);
                            if (callback != null) callback.onError(msg);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<RoommatePost>> call, @NonNull Throwable t) {
                        loading.setValue(false);
                        String msg = "Lỗi kết nối: " + (t.getMessage() != null ? t.getMessage() : "");
                        errorMessage.setValue(msg);
                        if (callback != null) callback.onError(msg);
                    }
                });
    }

    /**
     * Tạo tin tìm bạn ở ghép mới lên Backend (server đồng thời bật need_roommate = true).
     */
    public void createPost(@NonNull String token, @NonNull RoommatePost post, @Nullable ActionCallback callback) {
        loading.setValue(true);
        errorMessage.setValue(null);
        RetrofitClient.getApiService().createRoommatePost(token, post)
                .enqueue(new Callback<ApiResponse<RoommatePost>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<RoommatePost>> call,
                                           @NonNull Response<ApiResponse<RoommatePost>> response) {
                        loading.setValue(false);
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            RoommatePost created = response.body().getData();
                            activePostByRoom.put(created.getRentedRoomId(), created);
                            currentRoomPost.setValue(created);
                            if (callback != null) callback.onSuccess(created);
                        } else {
                            String msg = extractError(response, "Không thể đăng tin tìm bạn ở ghép");
                            errorMessage.setValue(msg);
                            if (callback != null) callback.onError(msg);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<RoommatePost>> call, @NonNull Throwable t) {
                        loading.setValue(false);
                        String msg = "Lỗi kết nối: " + (t.getMessage() != null ? t.getMessage() : "");
                        errorMessage.setValue(msg);
                        if (callback != null) callback.onError(msg);
                    }
                });
    }

    /**
     * Cập nhật tin tìm bạn ở ghép đã đăng.
     */
    public void updatePost(@NonNull String token, @NonNull RoommatePost post, @Nullable ActionCallback callback) {
        loading.setValue(true);
        errorMessage.setValue(null);
        RetrofitClient.getApiService().updateRoommatePost(token, post.getId(), post)
                .enqueue(new Callback<ApiResponse<RoommatePost>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<RoommatePost>> call,
                                           @NonNull Response<ApiResponse<RoommatePost>> response) {
                        loading.setValue(false);
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            RoommatePost updated = response.body().getData();
                            activePostByRoom.put(updated.getRentedRoomId(), updated);
                            currentRoomPost.setValue(updated);
                            if (callback != null) callback.onSuccess(updated);
                        } else {
                            String msg = extractError(response, "Không thể cập nhật tin ở ghép");
                            errorMessage.setValue(msg);
                            if (callback != null) callback.onError(msg);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<RoommatePost>> call, @NonNull Throwable t) {
                        loading.setValue(false);
                        String msg = "Lỗi kết nối: " + (t.getMessage() != null ? t.getMessage() : "");
                        errorMessage.setValue(msg);
                        if (callback != null) callback.onError(msg);
                    }
                });
    }

    /**
     * Cập nhật trạng thái tin (ACTIVE <-> CLOSED) lên Backend.
     */
    public void updatePostStatus(@NonNull String token,
                                 long postId,
                                 long rentedRoomId,
                                 @NonNull RoommatePost.Status status,
                                 @Nullable ActionCallback callback) {
        loading.setValue(true);
        errorMessage.setValue(null);
        Map<String, String> body = Collections.singletonMap("status", status.name());
        RetrofitClient.getApiService().updateRoommatePostStatus(token, postId, body)
                .enqueue(new Callback<ApiResponse<RoommatePost>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<RoommatePost>> call,
                                           @NonNull Response<ApiResponse<RoommatePost>> response) {
                        loading.setValue(false);
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            RoommatePost updated = response.body().getData();
                            if (status == RoommatePost.Status.CLOSED) {
                                activePostByRoom.remove(rentedRoomId);
                                currentRoomPost.setValue(null);
                            } else if (updated != null) {
                                activePostByRoom.put(rentedRoomId, updated);
                                currentRoomPost.setValue(updated);
                            }
                            if (callback != null) callback.onSuccess(updated);
                        } else {
                            String msg = extractError(response, "Không thể cập nhật trạng thái tin");
                            errorMessage.setValue(msg);
                            if (callback != null) callback.onError(msg);
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<RoommatePost>> call, @NonNull Throwable t) {
                        loading.setValue(false);
                        String msg = "Lỗi kết nối: " + (t.getMessage() != null ? t.getMessage() : "");
                        errorMessage.setValue(msg);
                        if (callback != null) callback.onError(msg);
                    }
                });
    }

    private String extractError(Response<?> response, String fallback) {
        try {
            if (response.errorBody() != null) {
                String raw = response.errorBody().string();
                org.json.JSONObject obj = new org.json.JSONObject(raw);
                if (obj.has("message") && !obj.isNull("message")) {
                    return obj.getString("message");
                }
            }
        } catch (Exception ignored) {}
        return fallback + " (" + response.code() + ")";
    }
}
