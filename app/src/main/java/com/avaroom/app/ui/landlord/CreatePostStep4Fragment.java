package com.avaroom.app.ui.landlord;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.RoomResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentCreatePostStep4Binding;
import com.avaroom.app.utils.TokenManager;
import java.text.NumberFormat;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CreatePostStep4Fragment extends Fragment {

    private FragmentCreatePostStep4Binding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentCreatePostStep4Binding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Return button
        binding.btnBackStep4.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        bindPreview(getArguments());

        // Publish / Post button
        binding.btnPublishPost.setOnClickListener(v -> {
            publishPost(v);
        });
    }

    private void bindPreview(@Nullable Bundle args) {
        if (args == null || binding == null) return;
        binding.tvPreviewTitle.setText(args.getString("title", ""));
        binding.tvPreviewAddress.setText(args.getString("street_address", ""));
        long price = args.getLong("price", 0);
        binding.tvPreviewPrice.setText(NumberFormat.getNumberInstance(new Locale("vi", "VN")).format(price) + " đ");
        double area = args.getDouble("area_sqm", 0);
        String roomType = args.getString("room_type", "");
        binding.tvPreviewBadge.setText(area + " m² • " + roomType);
    }

    private void publishPost(View view) {
        String token = TokenManager.getToken(requireContext());
        if (token == null) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập lại", Toast.LENGTH_SHORT).show();
            return;
        }

        Bundle args = getArguments();
        if (args == null || !args.containsKey("title") || !args.containsKey("street_address")) {
            Toast.makeText(requireContext(), "Thiếu thông tin phòng từ bước 1", Toast.LENGTH_SHORT).show();
            return;
        }

        Map<String, Object> request = new HashMap<>();
        request.put("title", args.getString("title"));
        request.put("description", "");
        request.put("price", args.getLong("price"));
        request.put("area_sqm", args.getDouble("area_sqm", 20.0));
        request.put("street_address", args.getString("street_address"));
        request.put("district", args.getString("district", "Khác"));
        request.put("province", args.getString("province", "Hà Nội"));
        request.put("room_type", args.getString("room_type", "PRIVATE_ROOM"));

        RetrofitClient.getApiService().createRoom(token, request).enqueue(new Callback<ApiResponse<RoomResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<RoomResponse>> call, @NonNull Response<ApiResponse<RoomResponse>> response) {
                if (!isAdded()) return;
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    Toast.makeText(requireContext(), "Đăng tin phòng trọ thành công! Đã thêm vào danh sách quản lý.", Toast.LENGTH_LONG).show();
                    Navigation.findNavController(view).popBackStack(R.id.landlordDashboardFragment, false);
                } else {
                    String msg = (response.body() != null && response.body().getMessage() != null)
                            ? response.body().getMessage()
                            : "Đăng tin thất bại (" + response.code() + ")";
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<RoomResponse>> call, @NonNull Throwable t) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
