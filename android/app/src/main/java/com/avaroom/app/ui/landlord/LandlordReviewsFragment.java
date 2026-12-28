package com.avaroom.app.ui.landlord;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.ReviewResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.utils.TokenManager;

import java.util.Collections;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LandlordReviewsFragment extends Fragment implements LandlordReviewAdapter.OnReplyClickListener {
    private View root;
    private RecyclerView reviewsList;
    private TextView emptyState;
    private View progress;
    private LandlordReviewAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_landlord_reviews, container, false);
        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        view.findViewById(R.id.btn_back_landlord_reviews)
                .setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        reviewsList = view.findViewById(R.id.rv_landlord_reviews);
        emptyState = view.findViewById(R.id.tv_landlord_reviews_empty);
        progress = view.findViewById(R.id.progress_landlord_reviews);
        adapter = new LandlordReviewAdapter(this);
        reviewsList.setLayoutManager(new LinearLayoutManager(requireContext()));
        reviewsList.setAdapter(adapter);
    }

    @Override
    public void onResume() {
        super.onResume();
        loadReviews();
    }

    private void loadReviews() {
        if (root == null) return;
        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập để xem đánh giá", Toast.LENGTH_SHORT).show();
            return;
        }
        progress.setVisibility(View.VISIBLE);
        RetrofitClient.getApiService().getLandlordReviews(token)
                .enqueue(new Callback<ApiResponse<ReviewResponse.ReviewsData>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<ReviewResponse.ReviewsData>> call,
                                           @NonNull Response<ApiResponse<ReviewResponse.ReviewsData>> response) {
                        if (root == null || !isAdded()) return;
                        progress.setVisibility(View.GONE);
                        if (!response.isSuccessful() || response.body() == null
                                || response.body().getData() == null) {
                            Toast.makeText(requireContext(), "Không tải được đánh giá (" + response.code() + ")",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        java.util.List<ReviewResponse> reviews = response.body().getData().getReviews();
                        adapter.setReviews(reviews);
                        emptyState.setVisibility(reviews == null || reviews.isEmpty()
                                ? View.VISIBLE : View.GONE);
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<ReviewResponse.ReviewsData>> call,
                                          @NonNull Throwable t) {
                        if (root == null || !isAdded()) return;
                        progress.setVisibility(View.GONE);
                        Toast.makeText(requireContext(), "Lỗi kết nối khi tải đánh giá", Toast.LENGTH_LONG).show();
                    }
                });
    }

    @Override
    public void onReply(ReviewResponse review, String reply) {
        if (reply == null || reply.trim().isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng nhập nội dung phản hồi", Toast.LENGTH_SHORT).show();
            return;
        }
        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) return;
        RetrofitClient.getApiService().replyToRoomReview(token, review.getId(),
                        Collections.singletonMap("reply", reply.trim()))
                .enqueue(new Callback<ApiResponse<ReviewResponse>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<ReviewResponse>> call,
                                           @NonNull Response<ApiResponse<ReviewResponse>> response) {
                        if (root == null || !isAdded()) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            Toast.makeText(requireContext(), "Đã gửi phản hồi", Toast.LENGTH_SHORT).show();
                            loadReviews();
                        } else {
                            Toast.makeText(requireContext(), "Không gửi được phản hồi (" + response.code() + ")",
                                    Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<ReviewResponse>> call, @NonNull Throwable t) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), "Lỗi kết nối khi gửi phản hồi", Toast.LENGTH_LONG).show();
                    }
                });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
        reviewsList = null;
        emptyState = null;
        progress = null;
        adapter = null;
    }
}
