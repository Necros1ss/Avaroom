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
import androidx.recyclerview.widget.LinearLayoutManager;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.RoomResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentStudentLandlordProfileBinding;
import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LandlordProfileFragment extends Fragment {

    private FragmentStudentLandlordProfileBinding binding;
    private long landlordId = -1L;
    private String partnerName = "Chủ trọ";
    private RoomCardAdapter roomAdapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentStudentLandlordProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (getArguments() != null) {
            landlordId = getArguments().getLong("landlord_id", -1L);
            partnerName = getArguments().getString("partner_name", "Chủ trọ");
        }

        binding.btnBackProfile.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        binding.btnChatLandlord.setOnClickListener(v ->
                com.avaroom.app.utils.RoomActionHelper.openChatWithLandlord(
                        this, landlordId, -1L, partnerName, "", R.id.action_landlordProfile_to_chat));

        roomAdapter = new RoomCardAdapter(new RoomCardAdapter.OnRoomClickListener() {
            @Override
            public void onRoomClick(RoomResponse room) {
                if (!isAdded() || getView() == null || room == null) return;
                Bundle args = new Bundle();
                args.putLong("room_id", room.getId());
                Navigation.findNavController(requireView())
                        .navigate(R.id.action_landlordProfile_to_roomDetail, args);
            }

            @Override
            public void onSaveToggle(RoomResponse room, boolean isSaved) {
                com.avaroom.app.utils.RoomActionHelper.toggleSaveRoom(
                        LandlordProfileFragment.this, room.getId(), isSaved, null,
                        () -> { if (roomAdapter != null) roomAdapter.setRoomSaved(room.getId(), !isSaved); });
            }
        });
        binding.rvPublicLandlordRooms.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvPublicLandlordRooms.setAdapter(roomAdapter);

        if (landlordId > 0) {
            loadPublicProfile(landlordId);
        } else {
            binding.tvPublicLandlordName.setText(partnerName);
        }
    }

    private void loadPublicProfile(long id) {
        RetrofitClient.getApiService().getPublicLandlordProfile(id)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded() || binding == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            Map<String, Object> d = response.body().getData();
                            String name = d.get("full_name") != null ? String.valueOf(d.get("full_name")) : partnerName;
                            partnerName = name;
                            binding.tvPublicLandlordName.setText(name);
                            binding.tvPublicLandlordCode.setText("#AVR-" + id);

                            Object createdAt = d.get("created_at");
                            if (createdAt != null && String.valueOf(createdAt).length() >= 4) {
                                binding.tvPublicLandlordJoined.setText("Tham gia từ " + String.valueOf(createdAt).substring(0, 4));
                                binding.tvPublicLandlordJoined.setVisibility(View.VISIBLE);
                            } else {
                                binding.tvPublicLandlordJoined.setVisibility(View.GONE);
                            }

                            boolean verified = Boolean.TRUE.equals(d.get("is_verified"));
                            binding.tvPublicLandlordVerified.setText(verified
                                    ? "✅ Đã xác thực CCCD gắn chip"
                                    : "⏳ Chưa xác thực CCCD");

                            double avg = d.get("average_rating") instanceof Number
                                    ? ((Number) d.get("average_rating")).doubleValue() : 0.0;
                            int reviewCount = d.get("review_count") instanceof Number
                                    ? ((Number) d.get("review_count")).intValue() : 0;
                            int totalRooms = d.get("total_rooms") instanceof Number
                                    ? ((Number) d.get("total_rooms")).intValue() : 0;
                            binding.tvPublicLandlordRating.setText(reviewCount > 0
                                    ? String.format(Locale.US, "%.1f", avg) : "—");
                            binding.tvPublicLandlordReviewCount.setText(String.valueOf(reviewCount));
                            binding.tvPublicLandlordRoomsCount.setText(String.valueOf(totalRooms));
                            binding.tvPublicLandlordRoomsHeader.setText(totalRooms + " phòng đang mở thuê");

                            String addr = d.get("contact_address") != null ? String.valueOf(d.get("contact_address")) : "";
                            binding.tvPublicLandlordAddress.setText(!addr.isEmpty() ? addr : "Đang cập nhật khu vực quản lý");

                            List<RoomResponse> rooms = new ArrayList<>();
                            Object rawRooms = d.get("rooms");
                            if (rawRooms instanceof List) {
                                Gson gson = new Gson();
                                for (Object item : (List<?>) rawRooms) {
                                    RoomResponse r = gson.fromJson(gson.toJsonTree(item), RoomResponse.class);
                                    if (r != null && r.getId() > 0) rooms.add(r);
                                }
                            }
                            roomAdapter.setRooms(rooms);
                            binding.tvPublicLandlordRoomsEmpty.setVisibility(rooms.isEmpty() ? View.VISIBLE : View.GONE);
                            binding.rvPublicLandlordRooms.setVisibility(rooms.isEmpty() ? View.GONE : View.VISIBLE);
                        } else {
                            Toast.makeText(requireContext(), "Không thể tải hồ sơ chủ trọ", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
