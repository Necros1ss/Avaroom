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
    private boolean isPublishing = false;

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
        String street = args.getString("street_address", "");
        String dist = args.getString("district", "");
        String prov = args.getString("province", "");
        java.util.List<String> addrParts = new java.util.ArrayList<>();
        if (street != null && !street.trim().isEmpty()) addrParts.add(street.trim());
        if (dist != null && !dist.trim().isEmpty() && !"Khác".equalsIgnoreCase(dist.trim())) addrParts.add(dist.trim());
        if (prov != null && !prov.trim().isEmpty()) addrParts.add(prov.trim());
        binding.tvPreviewAddress.setText(android.text.TextUtils.join(", ", addrParts));
        long price = args.getLong("price", 0);
        String formattedPrice = NumberFormat.getNumberInstance(new Locale("vi", "VN")).format(price) + " đ";
        binding.tvPreviewPrice.setText(formattedPrice);
        double area = args.getDouble("area_sqm", 0);
        String roomTypeLabel = com.avaroom.app.utils.RoomActionHelper.formatRoomType(args.getString("room_type", ""));
        binding.tvPreviewBadge.setText(area + " m² • " + roomTypeLabel);

        java.util.ArrayList<String> uris = args.getStringArrayList("image_uris");
        int photoCount = uris != null ? uris.size() : 0;
        if (binding.tvPreviewPhotoCount != null) {
            binding.tvPreviewPhotoCount.setText(photoCount + " ảnh phòng trọ");
        }
        if (binding.tvPreviewArea != null) {
            binding.tvPreviewArea.setText(area + " m²");
        }
        if (binding.tvPreviewRoomType != null) {
            binding.tvPreviewRoomType.setText(roomTypeLabel);
        }
        if (binding.tvPreviewDeposit != null) {
            long deposit = args.getLong("deposit", -1L);
            if (deposit >= 0) {
                String formattedDeposit = NumberFormat.getNumberInstance(new Locale("vi", "VN")).format(deposit) + " đ";
                binding.tvPreviewDeposit.setText("Tiền cọc: " + formattedDeposit);
            } else {
                binding.tvPreviewDeposit.setText("Giá thuê: " + formattedPrice + "/tháng");
            }
        }
        if (binding.tvPreviewFloor != null) {
            binding.tvPreviewFloor.setText(dist != null && !dist.trim().isEmpty() ? dist : "TP. Hồ Chí Minh");
        }
    }

    private String formatRoomTypeLabel(String roomType) {
        if (roomType == null) return "Phòng trọ";
        switch (roomType) {
            case "MINI_APARTMENT": return "Chung cư mini";
            case "PRIVATE_ROOM": return "Phòng trọ riêng";
            case "WHOLE_HOUSE": return "Nhà nguyên căn";
            case "DORMITORY": return "Ký túc xá";
            case "SHARED_ROOM": return "Phòng ở ghép";
            default: return "Phòng trọ";
        }
    }

    private void publishPost(View view) {
        if (isPublishing) return;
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

        isPublishing = true;
        if (binding != null) binding.btnPublishPost.setEnabled(false);

        Map<String, Object> request = new HashMap<>();
        request.put("title", args.getString("title"));
        request.put("description", args.getString("description", ""));
        request.put("price", args.getLong("price"));
        request.put("area_sqm", args.getDouble("area_sqm", 20.0));
        request.put("street_address", args.getString("street_address"));
        request.put("district", args.getString("district", "Khác"));
        request.put("province", args.getString("province", "TP. Hồ Chí Minh"));
        request.put("room_type", args.getString("room_type", "PRIVATE_ROOM"));
        if (args.containsKey("gender_requirement")) {
            request.put("gender_requirement", args.getString("gender_requirement", "ANY"));
        }
        java.util.ArrayList<String> lifestyleTags = args.getStringArrayList("lifestyle_tags");
        if (lifestyleTags != null && !lifestyleTags.isEmpty()) {
            request.put("lifestyle_tags", lifestyleTags);
        }
        if (args.containsKey("deposit")) request.put("deposit", args.getLong("deposit"));
        if (args.containsKey("electricity_cost")) request.put("electricity_cost", args.getLong("electricity_cost"));
        if (args.containsKey("water_cost")) request.put("water_cost", args.getLong("water_cost"));
        if (args.containsKey("internet_cost")) request.put("internet_cost", args.getLong("internet_cost"));
        if (args.containsKey("parking_fee")) request.put("parking_fee", args.getLong("parking_fee"));
        if (args.containsKey("latitude")) request.put("latitude", args.getDouble("latitude"));
        if (args.containsKey("longitude")) request.put("longitude", args.getDouble("longitude"));
        if (args.containsKey("has_wifi")) request.put("has_wifi", args.getBoolean("has_wifi"));
        if (args.containsKey("has_ac")) request.put("has_ac", args.getBoolean("has_ac"));
        if (args.containsKey("has_parking")) request.put("has_parking", args.getBoolean("has_parking"));
        if (args.containsKey("has_private_bathroom")) request.put("has_private_bathroom", args.getBoolean("has_private_bathroom"));
        if (args.containsKey("has_kitchen")) request.put("has_kitchen", args.getBoolean("has_kitchen"));
        if (args.containsKey("has_security")) request.put("has_security", args.getBoolean("has_security"));
        java.util.ArrayList<String> availableSlots = args.getStringArrayList("available_slots");
        if (availableSlots != null && !availableSlots.isEmpty()) {
            request.put("available_slots", availableSlots);
        }
        java.util.ArrayList<String> imageUris = args.getStringArrayList("image_uris");
        java.util.List<String> publicUrls = new java.util.ArrayList<>();
        java.util.List<String> localUris = new java.util.ArrayList<>();
        if (imageUris != null) {
            for (String u : imageUris) {
                if (u == null || u.isEmpty()) continue;
                if (u.startsWith("http://") || u.startsWith("https://")) {
                    publicUrls.add(u);
                } else {
                    localUris.add(u);
                }
            }
        }

        if (!localUris.isEmpty()) {
            uploadLocalImagesThenCreate(view, token, request, localUris, publicUrls);
        } else {
            if (!publicUrls.isEmpty()) {
                request.put("images", publicUrls);
                request.put("image_urls", publicUrls);
            }
            submitCreateRoom(view, token, request);
        }
    }

    private void uploadLocalImagesThenCreate(View view, String token, Map<String, Object> request,
                                             java.util.List<String> localUris,
                                             java.util.List<String> publicUrls) {
        final android.content.Context appCtx = requireContext().getApplicationContext();
        final int maxPhotos = Math.min(localUris.size(), 10);
        com.avaroom.app.utils.ImageCompressUtils.runAsync(() -> {
            java.util.List<okhttp3.MultipartBody.Part> parts = new java.util.ArrayList<>();
            for (int i = 0; i < maxPhotos; i++) {
                android.net.Uri uri = android.net.Uri.parse(localUris.get(i));
                byte[] compressed = com.avaroom.app.utils.ImageCompressUtils.compressUriToJpeg(
                        appCtx, uri, 1600, 80, 2 * 1024 * 1024
                );
                if (compressed != null && compressed.length > 0) {
                    okhttp3.RequestBody body = okhttp3.RequestBody.create(compressed, okhttp3.MediaType.parse("image/jpeg"));
                    parts.add(okhttp3.MultipartBody.Part.createFormData("images", "room_" + i + ".jpg", body));
                }
            }

            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                if (!isAdded() || binding == null) return;
                if (parts.isEmpty()) {
                    if (!publicUrls.isEmpty()) {
                        request.put("images", publicUrls);
                        request.put("image_urls", publicUrls);
                    }
                    submitCreateRoom(view, token, request);
                    return;
                }

                RetrofitClient.getApiService().uploadRoomImages(token, parts)
                        .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                            @Override
                            @SuppressWarnings("unchecked")
                            public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                                   @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                                if (!isAdded() || binding == null) return;
                                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                        && response.body().getData() != null) {
                                    Object rawUrls = response.body().getData().get("urls");
                                    if (rawUrls instanceof java.util.List) {
                                        for (Object u : (java.util.List<?>) rawUrls) {
                                            if (u != null) publicUrls.add(String.valueOf(u));
                                        }
                                    }
                                    if (!publicUrls.isEmpty()) {
                                        request.put("images", publicUrls);
                                        request.put("image_urls", publicUrls);
                                    }
                                    submitCreateRoom(view, token, request);
                                } else {
                                    isPublishing = false;
                                    binding.btnPublishPost.setEnabled(true);
                                    Toast.makeText(requireContext(), "Tải ảnh phòng thất bại (" + response.code() + ")", Toast.LENGTH_LONG).show();
                                }
                            }

                            @Override
                            public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                                if (!isAdded() || binding == null) return;
                                isPublishing = false;
                                binding.btnPublishPost.setEnabled(true);
                                Toast.makeText(requireContext(), "Lỗi tải ảnh: " + t.getMessage(), Toast.LENGTH_LONG).show();
                            }
                        });
            });
        });
    }

    private void submitCreateRoom(View view, String token, Map<String, Object> request) {
        RetrofitClient.getApiService().createRoom(token, request).enqueue(new Callback<ApiResponse<RoomResponse>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<RoomResponse>> call, @NonNull Response<ApiResponse<RoomResponse>> response) {
                isPublishing = false;
                if (!isAdded() || binding == null) return;
                binding.btnPublishPost.setEnabled(true);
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
                isPublishing = false;
                if (!isAdded() || binding == null) return;
                binding.btnPublishPost.setEnabled(true);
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
