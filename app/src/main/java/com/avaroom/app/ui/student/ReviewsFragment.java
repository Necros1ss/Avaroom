package com.avaroom.app.ui.student;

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

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.ReviewResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentReviewsBinding;
import com.avaroom.app.utils.TokenManager;

import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ReviewsFragment extends Fragment {
    private FragmentReviewsBinding binding;
    private RoomReviewAdapter adapter;
    private long roomId = -1;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentReviewsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() != null) {
            roomId = getArguments().getLong("room_id", -1);
            String roomTitle = getArguments().getString("room_title");
            if (roomTitle != null && !roomTitle.trim().isEmpty()) {
                binding.tvReviewsRoomTitle.setText(roomTitle);
            }
        }

        adapter = new RoomReviewAdapter();
        binding.rvReviews.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvReviews.setAdapter(adapter);
        binding.swipeRefreshReviews.setOnRefreshListener(this::loadReviews);
        binding.btnBackReviews.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        binding.btnWriteReview.setOnClickListener(v -> openWriteReview(v));
    }

    @Override
    public void onResume() {
        super.onResume();
        loadReviews();
    }

    private void loadReviews() {
        if (binding == null) return;
        if (roomId <= 0) {
            binding.swipeRefreshReviews.setRefreshing(false);
            binding.tvReviewsEmpty.setText("Không xác định được phòng cần xem đánh giá.");
            binding.tvReviewsEmpty.setVisibility(View.VISIBLE);
            return;
        }

        binding.swipeRefreshReviews.setRefreshing(true);
        String token = TokenManager.getToken(requireContext());
        String authHeader = (token != null && !token.isEmpty()) ? token : null;
        RetrofitClient.getApiService().getRoomReviews(authHeader, roomId)
                .enqueue(new Callback<ApiResponse<ReviewResponse.ReviewsData>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<ReviewResponse.ReviewsData>> call,
                                           @NonNull Response<ApiResponse<ReviewResponse.ReviewsData>> response) {
                        if (binding == null || !isAdded()) return;
                        binding.swipeRefreshReviews.setRefreshing(false);
                        if (!response.isSuccessful() || response.body() == null
                                || response.body().getData() == null) {
                            binding.tvReviewsEmpty.setText("Không thể tải đánh giá. Hãy thử làm mới.");
                            binding.tvReviewsEmpty.setVisibility(View.VISIBLE);
                            return;
                        }

                        ReviewResponse.ReviewsData data = response.body().getData();
                        binding.btnWriteReview.setVisibility(data.isCanReview() ? View.VISIBLE : View.GONE);
                        List<ReviewResponse> reviews = data.getReviews();
                        adapter.setReviews(reviews);
                        ReviewResponse.Summary summary = data.getSummary();
                        int count = summary != null ? summary.getReviewCount()
                                : (reviews != null ? reviews.size() : 0);
                        double average = summary != null ? summary.getAverageRating() : 0;
                        binding.tvReviewsAverage.setText(count == 0 ? "—"
                                : String.format(Locale.getDefault(), "%.1f", average));
                        int filled = (int) Math.round(average);
                        binding.tvReviewsStars.setText(count == 0 ? ""
                                : "★★★★★".substring(0, filled) + "☆☆☆☆☆".substring(0, 5 - filled));
                        int[] dist = new int[6];
                        if (reviews != null) {
                            for (ReviewResponse r : reviews) {
                                int s = Math.max(1, Math.min(5, r.getRating()));
                                dist[s]++;
                            }
                        }
                        int total = reviews != null ? reviews.size() : 0;
                        android.widget.ProgressBar[] bars = {null, binding.pbStar1, binding.pbStar2,
                                binding.pbStar3, binding.pbStar4, binding.pbStar5};
                        TextView[] pcts = {null, binding.tvStarPct1, binding.tvStarPct2,
                                binding.tvStarPct3, binding.tvStarPct4, binding.tvStarPct5};
                        for (int s = 1; s <= 5; s++) {
                            int pct = total == 0 ? 0 : Math.round(dist[s] * 100f / total);
                            bars[s].setProgress(pct);
                            pcts[s].setText(pct + "%");
                        }
                        binding.tvReviewsCount.setText(count == 1
                                ? "1 đánh giá" : count + " đánh giá");
                        binding.tvReviewsEmpty.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
                        if (count == 0) {
                            binding.tvReviewsEmpty.setText("Chưa có đánh giá nào cho phòng này.");
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<ReviewResponse.ReviewsData>> call,
                                          @NonNull Throwable t) {
                        if (binding == null || !isAdded()) return;
                        binding.swipeRefreshReviews.setRefreshing(false);
                        binding.tvReviewsEmpty.setText("Lỗi kết nối khi tải đánh giá.");
                        binding.tvReviewsEmpty.setVisibility(View.VISIBLE);
                    }
                });
    }

    private void openWriteReview(View view) {
        if (roomId <= 0) {
            Toast.makeText(requireContext(), "Không xác định được phòng", Toast.LENGTH_SHORT).show();
            return;
        }
        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập để đánh giá", Toast.LENGTH_SHORT).show();
            return;
        }
        Bundle args = new Bundle();
        args.putLong("room_id", roomId);
        args.putString("room_title", binding.tvReviewsRoomTitle.getText().toString());
        Navigation.findNavController(view).navigate(R.id.action_reviews_to_writeReview, args);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
