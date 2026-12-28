package com.avaroom.app.ui.student;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.ReviewResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentWriteReviewBinding;
import com.avaroom.app.utils.TokenManager;

import java.util.HashMap;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class WriteReviewFragment extends Fragment {
    private FragmentWriteReviewBinding binding;
    private long roomId = -1;
    private boolean submitting;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentWriteReviewBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() != null) {
            roomId = getArguments().getLong("room_id", -1);
            String title = getArguments().getString("room_title");
            if (title != null && !title.trim().isEmpty()) {
                binding.tvWriteReviewRoomTitle.setText(title);
            }
        }

        binding.btnBackWriteReview.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        binding.ratingReview.setOnRatingBarChangeListener((ratingBar, value, fromUser) ->
                binding.tvReviewRatingValue.setText(Math.round(value) + "/5 sao"));
        binding.btnSubmitReview.setOnClickListener(v -> submitReview(v));
    }

    private void submitReview(View view) {
        if (submitting) return;
        if (roomId <= 0) {
            Toast.makeText(requireContext(), "Không xác định được phòng cần đánh giá", Toast.LENGTH_SHORT).show();
            return;
        }
        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập để đánh giá", Toast.LENGTH_SHORT).show();
            return;
        }
        String comment = binding.etReviewComment.getText().toString().trim();
        if (comment.isEmpty()) {
            binding.etReviewComment.setError("Vui lòng nhập bình luận chi tiết");
            return;
        }

        Map<String, Object> body = new HashMap<>();
        body.put("room_id", roomId);
        body.put("rating", Math.round(binding.ratingReview.getRating()));
        body.put("comment", comment);
        submitting = true;
        binding.btnSubmitReview.setEnabled(false);

        RetrofitClient.getApiService().createRoomReview(token, body)
                .enqueue(new Callback<ApiResponse<ReviewResponse>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<ReviewResponse>> call,
                                           @NonNull Response<ApiResponse<ReviewResponse>> response) {
                        if (binding == null || !isAdded()) return;
                        submitting = false;
                        binding.btnSubmitReview.setEnabled(true);
                        if (response.isSuccessful() && response.body() != null
                                && response.body().isSuccess()) {
                            Toast.makeText(requireContext(), "Gửi đánh giá thành công", Toast.LENGTH_SHORT).show();
                            Navigation.findNavController(view).navigateUp();
                        } else {
                            String fallback = response.code() == 409
                                    ? "Bạn đã đánh giá phòng này rồi"
                                    : "Không gửi được đánh giá (" + response.code() + ")";
                            String message = com.avaroom.app.utils.RoomActionHelper.extractErrorMessage(response, fallback);
                            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<ReviewResponse>> call,
                                          @NonNull Throwable t) {
                        if (binding == null || !isAdded()) return;
                        submitting = false;
                        binding.btnSubmitReview.setEnabled(true);
                        Toast.makeText(requireContext(), "Lỗi kết nối khi gửi đánh giá", Toast.LENGTH_LONG).show();
                    }
                });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
