package com.avaroom.app.ui.student;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.PopupMenu;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.RoomResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentSearchResultBinding;
import com.avaroom.app.utils.RoomActionHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SearchResultFragment extends Fragment {

    private FragmentSearchResultBinding binding;
    private RoomCardAdapter adapter;
    private final List<RoomResponse> currentRooms = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSearchResultBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnBackSearch.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        if (binding.btnFilterResult != null) {
            binding.btnFilterResult.setOnClickListener(v -> Navigation.findNavController(v).navigate(R.id.filterFragment));
        }

        setupRecyclerView();
        setupSortDropdown();
        loadSearchResults();
    }

    private void setupRecyclerView() {
        adapter = new RoomCardAdapter(new RoomCardAdapter.OnRoomClickListener() {
            @Override
            public void onRoomClick(RoomResponse room) {
                Bundle args = new Bundle();
                args.putLong("room_id", room.getId());
                Navigation.findNavController(requireView()).navigate(R.id.action_search_to_roomDetail, args);
            }

            @Override
            public void onSaveToggle(RoomResponse room, boolean isSaved) {
                RoomActionHelper.toggleSaveRoom(SearchResultFragment.this, room.getId(), isSaved, null, () -> {
                    if (adapter != null) adapter.setRoomSaved(room.getId(), !isSaved);
                });
            }
        });
        binding.rvSearchResults.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvSearchResults.setAdapter(adapter);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (adapter != null) {
            RoomActionHelper.loadSavedRoomIds(this, adapter);
        }
    }

    private void setupSortDropdown() {
        if (binding.layoutSortDropdown == null) return;
        binding.layoutSortDropdown.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(requireContext(), v);
            popup.getMenu().add(0, 1, 0, "Mới nhất");
            popup.getMenu().add(0, 2, 1, "Giá thấp đến cao");
            popup.getMenu().add(0, 3, 2, "Giá cao đến thấp");
            popup.getMenu().add(0, 4, 3, "Đánh giá cao nhất");

            popup.setOnMenuItemClickListener(item -> {
                if (binding.tvSortText != null) binding.tvSortText.setText(item.getTitle());
                List<RoomResponse> sorted = new ArrayList<>(currentRooms);
                switch (item.getItemId()) {
                    case 2:
                        Collections.sort(sorted, (a, b) -> Long.compare(a.getPrice(), b.getPrice()));
                        break;
                    case 3:
                        Collections.sort(sorted, (a, b) -> Long.compare(b.getPrice(), a.getPrice()));
                        break;
                    case 4:
                        Collections.sort(sorted, (a, b) -> Float.compare(
                                b.getAverageRating() != null ? b.getAverageRating() : 0f,
                                a.getAverageRating() != null ? a.getAverageRating() : 0f));
                        break;
                    default:
                        break;
                }
                adapter.setRooms(sorted);
                return true;
            });
            popup.show();
        });
    }

    private void loadSearchResults() {
        Map<String, String> filters = new HashMap<>();
        filters.put("limit", "50");
        Bundle args = getArguments();
        if (args != null) {
            putIfPresent(filters, "keyword", args.getString("keyword"));
            putIfPresent(filters, "min_price", args.getString("min_price"));
            putIfPresent(filters, "max_price", args.getString("max_price"));
            putIfPresent(filters, "room_type", args.getString("room_type"));
            putIfPresent(filters, "university_id", args.getString("university_id"));
            putIfPresent(filters, "radius_km", args.getString("radius_km"));
            putIfPresent(filters, "amenities", args.getString("amenities"));
            putIfPresent(filters, "has_wifi", args.getString("has_wifi"));
            putIfPresent(filters, "has_kitchen", args.getString("has_kitchen"));
            putIfPresent(filters, "has_parking", args.getString("has_parking"));
            putIfPresent(filters, "has_security", args.getString("has_security"));
        }

        binding.progressSearch.setVisibility(View.VISIBLE);
        binding.tvEmptySearch.setVisibility(View.GONE);

        RetrofitClient.getApiService().getRooms(filters).enqueue(new Callback<ApiResponse<RoomResponse.RoomsData>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<RoomResponse.RoomsData>> call,
                                   @NonNull Response<ApiResponse<RoomResponse.RoomsData>> response) {
                if (binding == null || !isAdded()) return;
                binding.progressSearch.setVisibility(View.GONE);

                if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                    List<RoomResponse> rooms = response.body().getData().getRooms();
                    currentRooms.clear();
                    if (rooms != null) currentRooms.addAll(rooms);
                    adapter.setRooms(currentRooms);
                    binding.tvResultCount.setText(currentRooms.size() + " kết quả");
                    binding.tvEmptySearch.setVisibility(currentRooms.isEmpty() ? View.VISIBLE : View.GONE);
                } else {
                    binding.tvResultCount.setText("0 kết quả");
                    binding.tvEmptySearch.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<RoomResponse.RoomsData>> call, @NonNull Throwable t) {
                if (binding == null || !isAdded()) return;
                binding.progressSearch.setVisibility(View.GONE);
                binding.tvEmptySearch.setVisibility(View.VISIBLE);
                Toast.makeText(requireContext(), "Lỗi tải kết quả tìm kiếm", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void putIfPresent(Map<String, String> map, String key, String value) {
        if (value != null && !value.trim().isEmpty()) {
            map.put(key, value.trim());
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
