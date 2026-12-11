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
    private final Map<String, String> activeFilters = new HashMap<>();
    private String universityNameLabel;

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
        initFiltersFromArgs();
        renderFilterChips();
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

    private void initFiltersFromArgs() {
        activeFilters.clear();
        activeFilters.put("limit", "50");
        universityNameLabel = null;
        Bundle args = getArguments();
        if (args != null) {
            putIfPresent(activeFilters, "keyword", args.getString("keyword"));
            putIfPresent(activeFilters, "min_price", args.getString("min_price"));
            putIfPresent(activeFilters, "max_price", args.getString("max_price"));
            putIfPresent(activeFilters, "room_type", args.getString("room_type"));
            putIfPresent(activeFilters, "university_id", args.getString("university_id"));
            putIfPresent(activeFilters, "radius_km", args.getString("radius_km"));
            putIfPresent(activeFilters, "amenities", args.getString("amenities"));
            putIfPresent(activeFilters, "has_wifi", args.getString("has_wifi"));
            putIfPresent(activeFilters, "has_kitchen", args.getString("has_kitchen"));
            putIfPresent(activeFilters, "has_parking", args.getString("has_parking"));
            putIfPresent(activeFilters, "has_security", args.getString("has_security"));
            universityNameLabel = args.getString("university_name");
        }
    }

    private void renderFilterChips() {
        if (binding == null || !isAdded()) return;
        binding.layoutActiveFilterChips.removeAllViews();

        List<String[]> chips = new ArrayList<>(); // [key, label]
        String kw = activeFilters.get("keyword");
        if (kw != null) chips.add(new String[]{"keyword", "Từ khóa: " + kw});

        String rt = activeFilters.get("room_type");
        if (rt != null) chips.add(new String[]{"room_type", RoomActionHelper.formatRoomType(rt)});

        String minP = activeFilters.get("min_price");
        String maxP = activeFilters.get("max_price");
        if (minP != null || maxP != null) {
            String label = (minP != null ? formatMillion(minP) : "0") + " - " + (maxP != null ? formatMillion(maxP) : "Không giới hạn");
            chips.add(new String[]{"price", label});
        }

        String rad = activeFilters.get("radius_km");
        if (rad != null) {
            chips.add(new String[]{"radius_km", "≤ " + rad + "km"});
            binding.pillSearchRadius.setVisibility(View.VISIBLE);
            binding.tvSearchRadiusBadge.setText("≤ " + rad + "km");
        } else {
            binding.pillSearchRadius.setVisibility(View.GONE);
        }

        if ("true".equalsIgnoreCase(activeFilters.get("has_wifi"))) chips.add(new String[]{"has_wifi", "WiFi"});
        if ("true".equalsIgnoreCase(activeFilters.get("has_kitchen"))) chips.add(new String[]{"has_kitchen", "Có bếp"});
        if ("true".equalsIgnoreCase(activeFilters.get("has_parking"))) chips.add(new String[]{"has_parking", "Giữ xe"});
        if ("true".equalsIgnoreCase(activeFilters.get("has_security"))) chips.add(new String[]{"has_security", "An ninh 24/7"});
        String am = activeFilters.get("amenities");
        if (am != null) chips.add(new String[]{"amenities", am});
        String uniId = activeFilters.get("university_id");
        if (uniId != null) {
            String uLabel = universityNameLabel != null && !universityNameLabel.trim().isEmpty()
                    ? universityNameLabel.trim() : "Quanh trường đã chọn";
            chips.add(new String[]{"university_id", uLabel});
            binding.tvSearchSubtitle.setText("🎓 " + uLabel);
        } else if (kw != null) {
            binding.tvSearchSubtitle.setText("🔍 Tìm kiếm: " + kw);
        } else {
            binding.tvSearchSubtitle.setText("Danh sách phòng trọ phù hợp");
        }

        int count = chips.size();
        if (count > 0) {
            binding.tvFilterCountBadge.setText(String.valueOf(count));
            binding.tvFilterCountBadge.setVisibility(View.VISIBLE);
        } else {
            binding.tvFilterCountBadge.setVisibility(View.GONE);
        }

        float d = getResources().getDisplayMetrics().density;
        int padH = (int) (10 * d);
        int padV = (int) (6 * d);
        int marginEnd = (int) (6 * d);
        for (String[] chip : chips) {
            android.widget.TextView tv = new android.widget.TextView(requireContext());
            tv.setText(chip[1] + " ✕");
            tv.setTextSize(11f);
            tv.setTypeface(null, android.graphics.Typeface.BOLD);
            tv.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(), R.color.student_text_primary));
            tv.setBackgroundResource(R.drawable.student_search_bg_filter_blue);
            tv.setPadding(padH, padV, padH, padV);
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(marginEnd);
            tv.setLayoutParams(lp);
            tv.setOnClickListener(v -> {
                if ("price".equals(chip[0])) {
                    activeFilters.remove("min_price");
                    activeFilters.remove("max_price");
                } else {
                    activeFilters.remove(chip[0]);
                }
                renderFilterChips();
                loadSearchResults();
            });
            binding.layoutActiveFilterChips.addView(tv);
        }
    }

    private String formatMillion(String raw) {
        try {
            double val = Double.parseDouble(raw);
            if (val >= 1_000_000) {
                double m = val / 1_000_000.0;
                return (m == Math.floor(m) ? String.valueOf((long) m) : String.format(java.util.Locale.US, "%.1f", m)) + "M";
            }
            return raw;
        } catch (NumberFormatException e) {
            return raw;
        }
    }

    private void loadSearchResults() {
        Map<String, String> filters = new HashMap<>(activeFilters);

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
