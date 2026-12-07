package com.avaroom.app.ui.landlord;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.RoomResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.utils.TokenManager;
import java.text.NumberFormat;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PostDetailFragment extends Fragment {

    private TextView tvDetailTitle, tvDetailAddress, tvDetailPrice, tvDetailAreaType;
    private long roomId = -1L;
    private RoomResponse currentRoom;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_post_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        View btnBack = view.findViewById(R.id.btn_back_post_detail);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        }

        tvDetailTitle = view.findViewById(R.id.tv_detail_title);
        tvDetailAddress = view.findViewById(R.id.tv_detail_address);
        tvDetailPrice = view.findViewById(R.id.tv_detail_price);
        tvDetailAreaType = view.findViewById(R.id.tv_detail_area_type);
        View btnEditAction = view.findViewById(R.id.btn_edit_post_action);

        if (getArguments() != null) {
            roomId = getArguments().getLong("room_id", -1L);
        }

        if (btnEditAction != null) {
            btnEditAction.setOnClickListener(v -> showEditDialog());
        }

        if (roomId > 0) {
            loadRoomDetail();
        } else {
            Toast.makeText(requireContext(), "Không tìm thấy mã phòng", Toast.LENGTH_SHORT).show();
        }
    }

    private void loadRoomDetail() {
        RetrofitClient.getApiService().getRoomById(roomId).enqueue(new Callback<ApiResponse<RoomResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<RoomResponse>> call,
                                   @NonNull Response<ApiResponse<RoomResponse>> response) {
                if (!isAdded()) return;
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                        && response.body().getData() != null) {
                    currentRoom = response.body().getData();
                    bindRoom(currentRoom);
                } else {
                    String msg = (response.body() != null && response.body().getMessage() != null)
                            ? response.body().getMessage()
                            : "Không thể tải chi tiết phòng (" + response.code() + ")";
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<RoomResponse>> call, @NonNull Throwable t) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void bindRoom(RoomResponse room) {
        if (tvDetailTitle != null) tvDetailTitle.setText(room.getTitle());
        if (tvDetailAddress != null && room.getAddress() != null) tvDetailAddress.setText(room.getAddress());
        if (tvDetailPrice != null) tvDetailPrice.setText(formatPrice(room.getPrice()));
        if (tvDetailAreaType != null) {
            String type = room.getRoomType() != null ? room.getRoomType() : "";
            tvDetailAreaType.setText(room.getArea() + " m² • " + type);
        }
    }

    private String formatPrice(long price) {
        return NumberFormat.getNumberInstance(new Locale("vi", "VN")).format(price) + " đ/th";
    }

    private void showEditDialog() {
        if (getContext() == null || roomId <= 0) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        builder.setTitle("Chỉnh sửa thông tin phòng trọ");

        LinearLayout layout = new LinearLayout(getContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 32, 48, 32);

        final EditText inputTitle = new EditText(getContext());
        inputTitle.setHint("Tiêu đề phòng trọ");
        if (currentRoom != null && currentRoom.getTitle() != null) {
            inputTitle.setText(currentRoom.getTitle());
        } else if (tvDetailTitle != null) {
            inputTitle.setText(tvDetailTitle.getText().toString());
        }
        layout.addView(inputTitle);

        final EditText inputPrice = new EditText(getContext());
        inputPrice.setHint("Giá thuê (VNĐ/tháng)");
        inputPrice.setInputType(InputType.TYPE_CLASS_NUMBER);
        if (currentRoom != null) {
            inputPrice.setText(String.valueOf(currentRoom.getPrice()));
        }
        layout.addView(inputPrice);

        final EditText inputDesc = new EditText(getContext());
        inputDesc.setHint("Mô tả phòng trọ");
        inputDesc.setMinLines(2);
        if (currentRoom != null && currentRoom.getDescription() != null) {
            inputDesc.setText(currentRoom.getDescription());
        }
        layout.addView(inputDesc);

        final String[] statusKeys = {"AVAILABLE", "RENTED", "HIDDEN"};
        final String[] statusLabels = {"Còn trống (AVAILABLE)", "Đã cho thuê (RENTED)", "Ẩn tin (HIDDEN)"};
        final android.widget.Spinner spStatus = new android.widget.Spinner(getContext());
        spStatus.setAdapter(new android.widget.ArrayAdapter<>(getContext(),
                android.R.layout.simple_spinner_dropdown_item, statusLabels));
        if (currentRoom != null && currentRoom.getStatus() != null) {
            for (int i = 0; i < statusKeys.length; i++) {
                if (statusKeys[i].equalsIgnoreCase(currentRoom.getStatus())) {
                    spStatus.setSelection(i);
                    break;
                }
            }
        }
        layout.addView(spStatus);

        builder.setView(layout);

        builder.setPositiveButton("Lưu", (dialog, which) -> {
            String newTitle = inputTitle.getText().toString().trim();
            String priceRaw = inputPrice.getText().toString().replaceAll("[^0-9]", "");
            String newDesc = inputDesc.getText().toString().trim();
            String newStatus = statusKeys[spStatus.getSelectedItemPosition()];
            if (newTitle.isEmpty() || priceRaw.isEmpty()) {
                Toast.makeText(requireContext(), "Vui lòng nhập tiêu đề và giá hợp lệ", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                long newPrice = Long.parseLong(priceRaw);
                if (newPrice <= 0) {
                    Toast.makeText(requireContext(), "Giá thuê phải lớn hơn 0", Toast.LENGTH_SHORT).show();
                    return;
                }
                updateRoomOnServer(newTitle, newPrice, newDesc, newStatus);
            } catch (NumberFormatException e) {
                Toast.makeText(requireContext(), "Giá thuê không hợp lệ", Toast.LENGTH_SHORT).show();
            }
        });

        builder.setNegativeButton("Hủy", (dialog, which) -> dialog.cancel());
        builder.show();
    }

    private void updateRoomOnServer(String newTitle, long newPrice, String newDesc, String newStatus) {
        String token = TokenManager.getToken(requireContext());
        if (token == null) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập lại", Toast.LENGTH_SHORT).show();
            return;
        }

        Map<String, Object> body = new HashMap<>();
        body.put("title", newTitle);
        body.put("price", newPrice);
        body.put("description", newDesc);
        body.put("room_status", newStatus);

        RetrofitClient.getApiService().updateRoom(token, roomId, body).enqueue(new Callback<ApiResponse<RoomResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<RoomResponse>> call,
                                   @NonNull Response<ApiResponse<RoomResponse>> response) {
                if (!isAdded()) return;
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    loadRoomDetail();
                    Toast.makeText(requireContext(), "Cập nhật thông tin phòng trọ thành công!", Toast.LENGTH_SHORT).show();
                } else {
                    String msg = (response.body() != null && response.body().getMessage() != null)
                            ? response.body().getMessage()
                            : "Cập nhật thất bại (" + response.code() + ")";
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<RoomResponse>> call, @NonNull Throwable t) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        tvDetailTitle = null;
        tvDetailAddress = null;
        tvDetailPrice = null;
        tvDetailAreaType = null;
    }
}
