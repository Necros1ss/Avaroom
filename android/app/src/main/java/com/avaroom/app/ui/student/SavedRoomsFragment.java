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
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentSavedRoomsBinding;
import com.avaroom.app.utils.TokenManager;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SavedRoomsFragment extends Fragment {

    private static final String TAG = "SavedRoomsFragment";

    private FragmentSavedRoomsBinding binding;
    private RoomCardAdapter roomAdapter;
    private final List<RoomResponse> savedRoomsList = new ArrayList<>();
    private boolean isLoading = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSavedRoomsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Nút quay lại
        if (binding.btnBackSaved != null) {
            binding.btnBackSaved.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        }

        // Nút so sánh 2 phòng đã lưu
        if (binding.btnCompareSaved != null) {
            binding.btnCompareSaved.setOnClickListener(v -> openCompareFromSaved());
        }

        if (binding.tvTagAll != null) {
            binding.tvTagAll.setOnClickListener(v -> applySavedFilter(false));
        }
        if (binding.tvTagUnder35 != null) {
            binding.tvTagUnder35.setOnClickListener(v -> applySavedFilter(true));
        }

        setupRecyclerView();
        setupSwipeRefresh();
        loadSavedRooms();
    }

    private void setupRecyclerView() {
        roomAdapter = new RoomCardAdapter(new RoomCardAdapter.OnRoomClickListener() {
            @Override
            public void onRoomClick(RoomResponse room) {
                // Điều hướng sang chi tiết phòng trọ
                Bundle args = new Bundle();
                args.putLong("room_id", room.getId());
                Navigation.findNavController(requireView())
                        .navigate(R.id.action_saved_to_roomDetail, args);
            }

            @Override
            public void onSaveToggle(RoomResponse room, boolean isSaved) {
                // Nếu người dùng ấn bỏ lưu ở danh sách này
                if (!isSaved) {
                    removeSavedRoom(room);
                }
            }
        });

        binding.rvSavedRooms.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvSavedRooms.setAdapter(roomAdapter);
    }

    private void setupSwipeRefresh() {
        if (binding.swipeRefreshSaved != null) {
            binding.swipeRefreshSaved.setColorSchemeResources(R.color.student_accent_red, R.color.student_accent_blue);
            binding.swipeRefreshSaved.setOnRefreshListener(this::loadSavedRooms);
        }
    }

    private void loadSavedRooms() {
        if (isLoading) return;

        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) {
            if (binding.swipeRefreshSaved != null) binding.swipeRefreshSaved.setRefreshing(false);
            showEmptyState(true, "Vui lòng đăng nhập để xem danh sách phòng đã lưu");
            return;
        }

        isLoading = true;
        binding.progressBarSaved.setVisibility(View.VISIBLE);
        binding.layoutEmptySaved.setVisibility(View.GONE);

        RetrofitClient.getApiService().getSavedRooms(token, 1, 50)
                .enqueue(new Callback<ApiResponse<List<RoomResponse>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<List<RoomResponse>>> call,
                                           @NonNull Response<ApiResponse<List<RoomResponse>>> response) {
                        isLoading = false;
                        if (binding == null) return;

                        binding.progressBarSaved.setVisibility(View.GONE);
                        if (binding.swipeRefreshSaved != null) {
                            binding.swipeRefreshSaved.setRefreshing(false);
                        }

                        if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                            List<RoomResponse> rooms = response.body().getData();
                            savedRoomsList.clear();
                            savedRoomsList.addAll(rooms);
                            java.util.Set<Long> savedIds = new java.util.HashSet<>();
                            for (RoomResponse r : rooms) savedIds.add(r.getId());
                            roomAdapter.setSavedRoomIds(savedIds);
                            roomAdapter.setRooms(savedRoomsList);

                            // Cập nhật số lượng trên tag
                            if (binding.tvTagAll != null) {
                                binding.tvTagAll.setText("Tất cả (" + savedRoomsList.size() + ")");
                            }
                            updateCompareButtonVisibility();

                            if (savedRoomsList.isEmpty()) {
                                showEmptyState(true, "Chưa có phòng nào được lưu");
                            } else {
                                showEmptyState(false, null);
                            }
                        } else {
                            Log.e(TAG, "Không thể tải phòng đã lưu: HTTP " + response.code());
                            Toast.makeText(requireContext(), "Không thể tải danh sách phòng đã lưu", Toast.LENGTH_SHORT).show();
                            if (savedRoomsList.isEmpty()) {
                                showEmptyState(true, "Không thể tải danh sách phòng đã lưu");
                            }
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<List<RoomResponse>>> call, @NonNull Throwable t) {
                        isLoading = false;
                        if (binding == null) return;

                        binding.progressBarSaved.setVisibility(View.GONE);
                        if (binding.swipeRefreshSaved != null) {
                            binding.swipeRefreshSaved.setRefreshing(false);
                        }

                        Log.e(TAG, "Lỗi kết nối getSavedRooms: " + t.getMessage(), t);
                        Toast.makeText(requireContext(), "Lỗi kết nối mạng khi tải phòng đã lưu", Toast.LENGTH_SHORT).show();
                        if (savedRoomsList.isEmpty()) {
                            showEmptyState(true, "Lỗi kết nối mạng");
                        }
                    }
                });
    }

    private void removeSavedRoom(RoomResponse room) {
        com.avaroom.app.utils.RoomActionHelper.toggleSaveRoom(this, room.getId(), false, () -> {
            savedRoomsList.remove(room);
            roomAdapter.setRooms(savedRoomsList);
            if (binding != null && binding.tvTagAll != null) {
                binding.tvTagAll.setText("Tất cả (" + savedRoomsList.size() + ")");
            }
            updateCompareButtonVisibility();
            if (savedRoomsList.isEmpty()) {
                showEmptyState(true, "Chưa có phòng nào được lưu");
            }
        }, () -> {
            if (roomAdapter != null) roomAdapter.setRoomSaved(room.getId(), true);
        });
    }

    private void updateCompareButtonVisibility() {
        if (binding == null || binding.btnCompareSaved == null) return;
        binding.btnCompareSaved.setVisibility(savedRoomsList.size() >= 2 ? View.VISIBLE : View.GONE);
    }

    private void applySavedFilter(boolean under35Only) {
        if (binding == null || roomAdapter == null) return;
        List<RoomResponse> filtered = new ArrayList<>();
        for (RoomResponse r : savedRoomsList) {
            if (!under35Only || (r.getPrice() > 0 && r.getPrice() <= 3_500_000L)) {
                filtered.add(r);
            }
        }
        roomAdapter.setRooms(filtered);
        if (binding.tvTagAll != null && binding.tvTagUnder35 != null) {
            binding.tvTagAll.setBackgroundResource(under35Only
                    ? R.drawable.student_saved_bg_tag_inactive : R.drawable.student_saved_bg_tag_active);
            binding.tvTagAll.setTextColor(requireContext().getColor(under35Only
                    ? R.color.student_text_primary : R.color.student_white));
            binding.tvTagUnder35.setBackgroundResource(under35Only
                    ? R.drawable.student_saved_bg_tag_active : R.drawable.student_saved_bg_tag_inactive);
            binding.tvTagUnder35.setTextColor(requireContext().getColor(under35Only
                    ? R.color.student_white : R.color.student_text_primary));
        }
        showEmptyState(filtered.isEmpty(), under35Only ? "Không có phòng đã lưu dưới 3.5 triệu" : "Chưa có phòng nào được lưu");
    }

    private void openCompareFromSaved() {
        if (!isAdded() || savedRoomsList.size() < 2) {
            Toast.makeText(requireContext(), "Cần ít nhất 2 phòng đã lưu để so sánh", Toast.LENGTH_SHORT).show();
            return;
        }
        if (savedRoomsList.size() == 2) {
            navigateToCompare(savedRoomsList.get(0).getId(), savedRoomsList.get(1).getId());
            return;
        }

        String[] labels = new String[savedRoomsList.size()];
        boolean[] checked = new boolean[savedRoomsList.size()];
        for (int i = 0; i < savedRoomsList.size(); i++) {
            RoomResponse r = savedRoomsList.get(i);
            String title = r.getTitle() != null ? r.getTitle() : ("Phòng #" + r.getId());
            labels[i] = title + " (" + r.getFormattedPrice() + "/tháng)";
        }

        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(requireContext())
                .setTitle("Chọn 2 phòng để so sánh")
                .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> {
                    int count = 0;
                    for (boolean b : checked) if (b) count++;
                    if (isChecked && count > 2) {
                        checked[which] = false;
                        ((android.app.AlertDialog) d).getListView().setItemChecked(which, false);
                        Toast.makeText(requireContext(), "Chỉ chọn tối đa 2 phòng", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Hủy", null)
                .setPositiveButton("So sánh", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(btn -> {
            List<Long> chosenIds = new ArrayList<>();
            for (int i = 0; i < checked.length; i++) {
                if (checked[i]) chosenIds.add(savedRoomsList.get(i).getId());
            }
            if (chosenIds.size() != 2) {
                Toast.makeText(requireContext(), "Vui lòng chọn đúng 2 phòng", Toast.LENGTH_SHORT).show();
                return;
            }
            dialog.dismiss();
            navigateToCompare(chosenIds.get(0), chosenIds.get(1));
        }));
        dialog.show();
    }

    private void navigateToCompare(long roomId1, long roomId2) {
        if (!isAdded() || getView() == null) return;
        Bundle args = new Bundle();
        args.putLong(CompareRoomsFragment.ARG_ROOM_ID_1, roomId1);
        args.putLong(CompareRoomsFragment.ARG_ROOM_ID_2, roomId2);
        Navigation.findNavController(requireView())
                .navigate(R.id.action_saved_to_compare, args);
    }

    private void showEmptyState(boolean show, @Nullable String message) {
        if (binding == null) return;
        binding.layoutEmptySaved.setVisibility(show ? View.VISIBLE : View.GONE);
        binding.rvSavedRooms.setVisibility(show ? View.GONE : View.VISIBLE);
        if (show) updateCompareButtonVisibility();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
