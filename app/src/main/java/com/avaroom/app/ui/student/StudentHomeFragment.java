package com.avaroom.app.ui.student;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.RoomResponse;
import com.avaroom.app.data.remote.ApiService;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentStudentHomeBinding;
import com.avaroom.app.utils.TokenManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class StudentHomeFragment extends Fragment {

    private static final String TAG = "StudentHome";

    private FragmentStudentHomeBinding binding;
    private RoomCardAdapter roomAdapter;

    // Phân trang
    private int currentPage = 1;
    private static final int PAGE_SIZE = 10;
    private boolean isLoading = false;
    private boolean hasMorePages = true;
    private boolean isAiMode = false;
    private float recommendMinArea = 0f;
    private String recommendCategory = null;
    private float recommendMinLandlordRating = 0f;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentStudentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        setupRecyclerView();
        setupClickListeners();
        loadRooms(true); // load trang đầu tiên
    }

    // ── Setup RecyclerView ─────────────────────────────────────────────────────

    private void setupRecyclerView() {
        roomAdapter = new RoomCardAdapter(new RoomCardAdapter.OnRoomClickListener() {
            @Override
            public void onRoomClick(RoomResponse room) {
                // Truyền roomId qua Bundle sang RoomDetailFragment
                Bundle args = new Bundle();
                args.putLong("room_id", room.getId());
                Navigation.findNavController(requireView())
                        .navigate(R.id.action_home_to_roomDetail, args);
            }

            @Override
            public void onSaveToggle(RoomResponse room, boolean isSaved) {
                toggleSaveRoom(room.getId(), isSaved);
            }
        });

        binding.rvRoomList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvRoomList.setAdapter(roomAdapter);

        // Infinite scroll: load thêm khi cuộn gần cuối
        binding.rvRoomList.addOnScrollListener(new androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull androidx.recyclerview.widget.RecyclerView rv, int dx, int dy) {
                LinearLayoutManager lm = (LinearLayoutManager) rv.getLayoutManager();
                if (lm == null) return;
                int lastVisible = lm.findLastCompletelyVisibleItemPosition();
                int total = lm.getItemCount();
                if (!isLoading && hasMorePages && lastVisible >= total - 3) {
                    loadRooms(false);
                }
            }
        });

        // Pull-to-refresh (nếu layout có SwipeRefreshLayout id=swipe_refresh)
        if (binding.swipeRefresh != null) {
            binding.swipeRefresh.setOnRefreshListener(() -> {
                if (isAiMode) {
                    loadRecommendedRooms();
                } else {
                    loadRooms(true);
                }
                com.avaroom.app.utils.RoomActionHelper.loadSavedRoomIds(this, roomAdapter);
            });
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (roomAdapter != null) {
            com.avaroom.app.utils.RoomActionHelper.loadSavedRoomIds(this, roomAdapter);
        }
        if (binding != null) {
            com.avaroom.app.utils.NotificationUiHelper.refreshUnreadBadge(
                    requireContext(), binding.tvNotifBadgeHome);
        }
    }

    // ── Lấy danh sách phòng từ API ─────────────────────────────────────────────

    private void loadRooms(boolean reset) {
        if (isLoading) return;
        isLoading = true;

        if (reset) {
            currentPage = 1;
            hasMorePages = true;
        }

        // Hiển thị loading state
        if (currentPage == 1) {
            binding.progressBarHome.setVisibility(View.VISIBLE);
            binding.tvEmptyState.setVisibility(View.GONE);
        }

        Map<String, String> filters = new HashMap<>();
        filters.put("page", String.valueOf(currentPage));
        filters.put("limit", String.valueOf(PAGE_SIZE));

        RetrofitClient.getApiService().getRooms(filters)
                .enqueue(new Callback<ApiResponse<RoomResponse.RoomsData>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<RoomResponse.RoomsData>> call,
                                           @NonNull Response<ApiResponse<RoomResponse.RoomsData>> response) {
                        isLoading = false;
                        if (!isAdded() || binding == null) return;
                        binding.progressBarHome.setVisibility(View.GONE);
                        if (binding.swipeRefresh != null) binding.swipeRefresh.setRefreshing(false);

                        if (response.isSuccessful() && response.body() != null
                                && response.body().getData() != null) {

                            RoomResponse.RoomsData data = response.body().getData();
                            List<RoomResponse> rooms = data.getRooms();

                            if (reset) {
                                roomAdapter.setRooms(rooms);
                            } else {
                                roomAdapter.appendRooms(rooms);
                            }

                            // Kiểm tra còn trang nữa không
                            RoomResponse.PaginationInfo pagination = data.getPagination();
                            if (pagination != null) {
                                hasMorePages = currentPage < pagination.getTotalPages();
                            } else {
                                hasMorePages = rooms != null && rooms.size() == PAGE_SIZE;
                            }

                            currentPage++;

                            // Hiển thị empty state nếu không có phòng
                            boolean isEmpty = roomAdapter.getItemCount() == 0;
                            binding.tvEmptyState.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
                            binding.rvRoomList.setVisibility(isEmpty ? View.GONE : View.VISIBLE);

                            Log.i(TAG, "Tải danh sách phòng thành công: " + (rooms != null ? rooms.size() : 0) + " phòng");
                        } else {
                            Log.e(TAG, "Lỗi API getRooms: HTTP " + response.code());
                            if (currentPage == 1) {
                                binding.tvEmptyState.setVisibility(View.VISIBLE);
                                binding.tvEmptyState.setText("Không thể tải danh sách phòng. Vui lòng thử lại.");
                            }
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<RoomResponse.RoomsData>> call,
                                          @NonNull Throwable t) {
                        isLoading = false;
                        if (!isAdded() || binding == null) return;
                        binding.progressBarHome.setVisibility(View.GONE);
                        if (binding.swipeRefresh != null) binding.swipeRefresh.setRefreshing(false);
                        Log.e(TAG, "Lỗi kết nối getRooms: " + t.getMessage(), t);
                        if (currentPage == 1) {
                            binding.tvEmptyState.setVisibility(View.VISIBLE);
                            binding.tvEmptyState.setText("Lỗi kết nối. Vui lòng kiểm tra mạng và thử lại.");
                        }
                    }
                });
    }

    // ── Setup click listeners (giữ nguyên từ bản cũ) ──────────────────────────

    private void setupClickListeners() {
        // Nút bộ lọc nâng cao
        binding.btnFilterDialog.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_home_to_filter));

        // Search bar
        binding.btnSearchHome.setOnClickListener(v -> openSearchWithKeyword(v));
        binding.etSearchHome.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                openSearchWithKeyword(v);
                return true;
            }
            return false;
        });

        // Thông báo
        binding.btnNotification.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_home_to_notifications));

        // Profile icon → eKYC
        if (binding.btnProfileHome != null) {
            binding.btnProfileHome.setOnClickListener(v ->
                    Navigation.findNavController(v).navigate(R.id.action_home_to_ekyc));
        }

        // Cài đặt nhu cầu tìm trọ cho Đề xuất
        if (binding.tvLocationSub != null) {
            binding.tvLocationSub.setOnClickListener(v -> openRecommendFilterSheet());
        }

        // Tìm bạn ở ghép
        if (binding.btnRoommateFeed != null) {
            binding.btnRoommateFeed.setOnClickListener(v ->
                    Navigation.findNavController(v).navigate(R.id.action_home_to_roommateFeed));
        }

        // Đề xuất phòng phù hợp (mở BottomSheet bộ lọc)
        if (binding.btnAiRecommend != null) {
            binding.btnAiRecommend.setOnClickListener(v -> openRecommendFilterSheet());
        }
    }

    private void openRecommendFilterSheet() {
        StudentPreferencesDialog.show(this, recommendMinArea, recommendMinLandlordRating, new StudentPreferencesDialog.OnRecommendFilterListener() {
            @Override
            public void onApply(float minArea, @Nullable String roomCategory, float minLandlordRating) {
                if (!isAdded() || binding == null) return;
                recommendMinArea = minArea;
                recommendCategory = roomCategory;
                recommendMinLandlordRating = minLandlordRating;
                isAiMode = true;
                if (binding.btnAiRecommend != null) binding.btnAiRecommend.setText("✨ Đề xuất ✓");
                if (binding.tvFeedTitle != null) binding.tvFeedTitle.setText("✨ Top 25 đề xuất");
                loadRecommendedRooms();
            }

            @Override
            public void onResetToLatest() {
                if (!isAdded() || binding == null) return;
                recommendMinArea = 0f;
                recommendCategory = null;
                recommendMinLandlordRating = 0f;
                isAiMode = false;
                if (binding.btnAiRecommend != null) binding.btnAiRecommend.setText("✨ Đề xuất");
                if (binding.tvFeedTitle != null) binding.tvFeedTitle.setText("Bài đăng mới nhất");
                loadRooms(true);
            }
        });
    }

    private void loadRecommendedRooms() {
        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập để xem phòng đề xuất", Toast.LENGTH_SHORT).show();
            isAiMode = false;
            if (binding.btnAiRecommend != null) binding.btnAiRecommend.setText("✨ Đề xuất");
            return;
        }
        isLoading = true;
        hasMorePages = false;
        binding.progressBarHome.setVisibility(View.VISIBLE);
        binding.tvEmptyState.setVisibility(View.GONE);

        RetrofitClient.getApiService().getRecommendedRooms(token, 25)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        isLoading = false;
                        if (!isAdded() || binding == null) return;
                        binding.progressBarHome.setVisibility(View.GONE);
                        if (binding.swipeRefresh != null) binding.swipeRefresh.setRefreshing(false);

                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            Object raw = response.body().getData().get("recommendations");
                            if (raw == null) raw = response.body().getData().get("rooms");
                            com.google.gson.Gson gson = new com.google.gson.Gson();
                            List<RoomResponse> recRooms = new java.util.ArrayList<>();
                            if (raw instanceof List) {
                                for (Object item : (List<?>) raw) {
                                    if (item instanceof Map) {
                                        Object roomObj = ((Map<?, ?>) item).containsKey("room")
                                                ? ((Map<?, ?>) item).get("room")
                                                : item;
                                        RoomResponse r = gson.fromJson(gson.toJsonTree(roomObj), RoomResponse.class);
                                        if (r != null && r.getId() > 0) recRooms.add(r);
                                    }
                                }
                            }
                            List<RoomResponse> filtered = filterRecommendedRooms(recRooms, recommendMinArea, recommendCategory, recommendMinLandlordRating);
                            roomAdapter.setRooms(filtered);
                            boolean isEmpty = filtered.isEmpty();
                            binding.tvEmptyState.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
                            binding.rvRoomList.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
                            if (isEmpty) binding.tvEmptyState.setText("Chưa có phòng đề xuất phù hợp với bộ lọc.");
                        } else {
                            Toast.makeText(requireContext(), "Không thể tải danh sách đề xuất (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        isLoading = false;
                        if (!isAdded() || binding == null) return;
                        binding.progressBarHome.setVisibility(View.GONE);
                        if (binding.swipeRefresh != null) binding.swipeRefresh.setRefreshing(false);
                        Toast.makeText(requireContext(), "Lỗi kết nối danh sách đề xuất: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    public static List<RoomResponse> filterRecommendedRooms(List<RoomResponse> rooms, float minArea, @Nullable String roomCategory) {
        return filterRecommendedRooms(rooms, minArea, roomCategory, 0f);
    }

    public static List<RoomResponse> filterRecommendedRooms(List<RoomResponse> rooms, float minArea, @Nullable String roomCategory, float minLandlordRating) {
        List<RoomResponse> out = new java.util.ArrayList<>();
        if (rooms == null) return out;
        for (RoomResponse r : rooms) {
            if (r == null) continue;
            if (minArea > 0f && r.getArea() < minArea) continue;
            if ("SHARED_ROOM".equals(roomCategory) && !"SHARED_ROOM".equals(r.getRoomType())) continue;
            if ("LANDLORD".equals(roomCategory) && "SHARED_ROOM".equals(r.getRoomType())) continue;
            if (minLandlordRating > 0f) {
                double rating = (r.getLandlord() != null && r.getLandlord().getAverageRating() != null)
                        ? r.getLandlord().getAverageRating()
                        : (r.getAverageRating() != null ? r.getAverageRating() : 0.0);
                if (rating < minLandlordRating) continue;
            }
            out.add(r);
        }
        return out;
    }

    private void openSearchWithKeyword(View v) {
        String keyword = binding.etSearchHome.getText() != null
                ? binding.etSearchHome.getText().toString().trim()
                : "";
        Bundle args = new Bundle();
        if (!keyword.isEmpty()) args.putString("keyword", keyword);
        Navigation.findNavController(v).navigate(R.id.action_home_to_search, args);
    }

    private void toggleSaveRoom(long roomId, boolean willSave)
    {
        com.avaroom.app.utils.RoomActionHelper.toggleSaveRoom(this, roomId, willSave, null, () -> {
            if (roomAdapter != null) roomAdapter.setRoomSaved(roomId, !willSave);
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
