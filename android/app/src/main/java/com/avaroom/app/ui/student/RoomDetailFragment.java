package com.avaroom.app.ui.student;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.RoomResponse;
import com.avaroom.app.data.remote.ApiService;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentRoomDetailBinding;
import com.avaroom.app.utils.TokenManager;
import com.bumptech.glide.Glide;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RoomDetailFragment extends Fragment {

    private static final String TAG = "RoomDetail";

    private FragmentRoomDetailBinding binding;
    private boolean isSaved = false;
    private boolean hasBookedAppointment = false;
    private boolean isOpeningChat = false;
    private long currentRoomId = -1;
    private RoomResponse currentRoom = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentRoomDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // 1. Lấy room_id truyền từ danh sách phòng
        if (getArguments() != null) {
            currentRoomId = getArguments().getLong("room_id", -1);
        }

        setupStaticListeners();

        // 2. Tải thông tin phòng từ API nếu có roomId hợp lệ
        if (currentRoomId > 0) {
            loadRoomDetail(currentRoomId);
            checkSavedStatus(currentRoomId); // <-- THÊM DÒNG NÀY
            checkAppointmentStatus(currentRoomId);
        } else {
            Log.w(TAG, "Không nhận được room_id hợp lệ, hiển thị mặc định");
        }
    }

    private void loadRoomDetail(long roomId) {
        String token = TokenManager.getToken(requireContext());
        RetrofitClient.getApiService().getRoomById(token, roomId)
                .enqueue(new Callback<ApiResponse<RoomResponse>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<RoomResponse>> call, @NonNull Response<ApiResponse<RoomResponse>> response) {
                        if (!isAdded() || binding == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                            currentRoom = response.body().getData();
                            bindRoomData(currentRoom);
                        } else {
                            Log.e(TAG, "Lỗi nạp chi tiết phòng: HTTP " + response.code());
                            Toast.makeText(requireContext(), "Không thể tải chi tiết phòng trọ", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<RoomResponse>> call, @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        Log.e(TAG, "Lỗi kết nối getRoomById: " + t.getMessage(), t);
                        Toast.makeText(requireContext(), "Lỗi kết nối khi tải chi tiết phòng", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void checkSavedStatus(long roomId) {
        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) return;
        RetrofitClient.getApiService().checkRoomSaved(token, roomId)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(@NonNull Call<Map<String, Object>> call, @NonNull Response<Map<String, Object>> response) {
                        if (!isAdded() || binding == null) return;
                        if (response.isSuccessful() && response.body() != null) {
                            Object isSavedObj = response.body().get("is_saved");
                            if (isSavedObj instanceof Boolean) {
                                isSaved = (Boolean) isSavedObj;
                                updateSaveButtonUi(isSaved, false);
                            }
                        }
                    }
                    @Override
                    public void onFailure(@NonNull Call<Map<String, Object>> call, @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        Log.e(TAG, "Lỗi kiểm tra trạng thái lưu phòng: " + t.getMessage());
                    }
                });
    }

    private void checkAppointmentStatus(long roomId) {
        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) return;

        RetrofitClient.getApiService().checkStudentRoomAppointment(token, roomId)
                .enqueue(new Callback<Map<String, Object>>() {
                    @Override
                    public void onResponse(@NonNull Call<Map<String, Object>> call, @NonNull Response<Map<String, Object>> response) {
                        if (!isAdded() || binding == null) return;
                        if (response.isSuccessful() && response.body() != null) {
                            Object hasBookedObj = response.body().get("has_booked");
                            if (hasBookedObj instanceof Boolean) {
                                hasBookedAppointment = (Boolean) hasBookedObj;
                            }
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<Map<String, Object>> call, @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        Log.e(TAG, "Lỗi kiểm tra lịch hẹn đã đặt: " + t.getMessage());
                    }
                });
    }

    private void bindRoomData(RoomResponse room) {
        if (binding == null || room == null) return;

        // Tiêu đề & Địa chỉ & Mã phòng
        if (binding.tvDetailRoomCode != null) {
            if (room.getId() > 0) {
                binding.tvDetailRoomCode.setText("#AVR-" + room.getId());
                binding.tvDetailRoomCode.setVisibility(View.VISIBLE);
            } else {
                binding.tvDetailRoomCode.setVisibility(View.GONE);
            }
        }
        if (binding.tvDetailTitle != null) {
            binding.tvDetailTitle.setText(room.getTitle());
        }
        if (binding.tvDetailAddress != null) {
            binding.tvDetailAddress.setText(room.getAddress());
        }

        // Giá tiền format "3.800.000"
        NumberFormat numFmt = NumberFormat.getNumberInstance(new Locale("vi", "VN"));
        if (binding.tvDetailPrice != null) {
            binding.tvDetailPrice.setText(numFmt.format(room.getPrice()));
        }
        if (binding.tvDetailDeposit != null) {
            Long dep = room.getDeposit();
            binding.tvDetailDeposit.setText(dep != null && dep > 0
                    ? "Tiền cọc: " + numFmt.format(dep) + " đ"
                    : "Tiền cọc: Không cọc / Thỏa thuận");
        }
        if (binding.tvDetailElectricity != null) {
            binding.tvDetailElectricity.setText(formatFee(numFmt, room.getElectricityCost(), "Thỏa thuận"));
        }
        if (binding.tvDetailWater != null) {
            binding.tvDetailWater.setText(formatFee(numFmt, room.getWaterCost(), "Thỏa thuận"));
        }
        if (binding.tvDetailInternet != null) {
            binding.tvDetailInternet.setText(formatFee(numFmt, room.getInternetCost(), "Miễn phí"));
        }
        if (binding.tvDetailParking != null) {
            Long parkFee = room.getParkingFee();
            binding.tvDetailParking.setText(formatFee(numFmt, parkFee, "Miễn phí"));
            if (binding.tvDetailParkingUnit != null) {
                binding.tvDetailParkingUnit.setVisibility(parkFee != null && parkFee > 0 ? View.VISIBLE : View.GONE);
            }
        }

        // Diện tích
        if (binding.tvDetailArea != null) {
            binding.tvDetailArea.setText(room.getFormattedArea());
        }
        if (binding.btnViewReviews != null) {
            double average = room.getAverageRating() != null ? room.getAverageRating() : 0;
            binding.btnViewReviews.setText(room.getReviewCount() == 0
                    ? "Chưa có đánh giá • Viết đánh giá"
                    : String.format(Locale.getDefault(), "★ %.1f (%d đánh giá) • Xem đánh giá",
                    average, room.getReviewCount()));
        }

        // Loại phòng & Trạng thái
        String formattedType = com.avaroom.app.utils.RoomActionHelper.formatRoomType(room.getRoomType());
        if (binding.tvDetailType != null && room.getRoomType() != null) {
            binding.tvDetailType.setText(formattedType);
        }
        if (binding.tvDetailSpecType != null) {
            binding.tvDetailSpecType.setText(formattedType);
        }
        if (binding.tvDetailSpecStatus != null) {
            binding.tvDetailSpecStatus.setText(com.avaroom.app.utils.RoomActionHelper.formatRoomStatus(room.getStatus()));
        }

        // Thông tin chủ trọ
        if (room.getLandlord() != null && binding.tvLandlordName != null) {
            binding.tvLandlordName.setText(room.getLandlord().getFullName());
        }
        if (binding.btnBookSchedule != null && room.getStatus() != null
                && !"AVAILABLE".equalsIgnoreCase(room.getStatus())) {
            binding.btnBookSchedule.setEnabled(false);
            binding.btnBookSchedule.setAlpha(0.6f);
            binding.btnBookSchedule.setText("RENTED".equalsIgnoreCase(room.getStatus())
                    ? "Phòng đã cho thuê" : "Tin đăng tạm ẩn");
        }
        if (binding.tvLandlordRatingSummary != null) {
            if (room.getLandlord() != null && room.getLandlord().getReviewCount() > 0 && room.getLandlord().getAverageRating() != null) {
                binding.tvLandlordRatingSummary.setText(String.format(Locale.getDefault(),
                        "★ %.1f • %d đánh giá • Xem hồ sơ →",
                        room.getLandlord().getAverageRating(), room.getLandlord().getReviewCount()));
            } else if (room.getReviewCount() > 0 && room.getAverageRating() != null) {
                binding.tvLandlordRatingSummary.setText(String.format(Locale.getDefault(),
                        "★ %.1f • %d đánh giá phòng • Xem hồ sơ →",
                        room.getAverageRating(), room.getReviewCount()));
            } else {
                binding.tvLandlordRatingSummary.setText("Chưa có đánh giá • Bấm để xem hồ sơ →");
            }
        }

        // Mô tả & Tiện ích
        if (binding.tvDetailDescription != null) {
            String desc = room.getDescription();
            binding.tvDetailDescription.setText(desc != null && !desc.trim().isEmpty()
                    ? desc.trim() : "Chủ trọ chưa cập nhật mô tả chi tiết.");
        }
        if (binding.tvDetailAmenities != null) {
            StringBuilder sb = new StringBuilder();
            if (room.isHasWifi()) sb.append("• WiFi   ");
            if (room.isHasAc()) sb.append("• Điều hòa   ");
            if (room.isHasParking()) sb.append("• Giữ xe   ");
            if (room.isHasPrivateBathroom()) sb.append("• WC riêng   ");
            if (room.isHasKitchen()) sb.append("• Bếp   ");
            if (room.isHasSecurity()) sb.append("• An ninh 24/7");
            binding.tvDetailAmenities.setText(sb.length() > 0 ? sb.toString().trim() : "Đang cập nhật tiện ích");
        }

        // Danh sách ảnh gallery (ẩn slot thừa thay vì lặp lại ảnh đầu)
        List<String> images = room.getImageUrls();
        int totalPhotos = (images != null && !images.isEmpty()) ? images.size() : 1;
        if (binding.tvDetailPhotoCount != null) {
            binding.tvDetailPhotoCount.setText("1 / " + totalPhotos);
        }
        ImageView[] galleryViews = {binding.ivGallery0, binding.ivGallery1, binding.ivGallery2, binding.ivGallery3, binding.ivGallery4};
        View[] thumbCards = {binding.cardThumb0, binding.cardThumb1, binding.cardThumb2, binding.cardThumb3, binding.cardThumb4};
        if (images != null && !images.isEmpty()) {
            for (int i = 0; i < galleryViews.length; i++) {
                boolean hasImage = i < images.size();
                if (galleryViews[i] != null) {
                    galleryViews[i].setVisibility(hasImage ? View.VISIBLE : View.GONE);
                    if (hasImage) {
                        Glide.with(this)
                                .load(images.get(i))
                                .placeholder(R.drawable.student_img_room_1)
                                .centerCrop()
                                .into(galleryViews[i]);
                    }
                }
                if (thumbCards[i] != null) {
                    thumbCards[i].setVisibility(hasImage ? View.VISIBLE : View.GONE);
                }
            }
        } else {
            for (int i = 0; i < galleryViews.length; i++) {
                boolean isFirst = (i == 0);
                if (galleryViews[i] != null) {
                    galleryViews[i].setVisibility(isFirst ? View.VISIBLE : View.GONE);
                    if (isFirst && room.getThumbnailUrl() != null) {
                        Glide.with(this)
                                .load(room.getThumbnailUrl())
                                .placeholder(R.drawable.student_img_room_1)
                                .centerCrop()
                                .into(galleryViews[i]);
                    }
                }
                if (thumbCards[i] != null) {
                    thumbCards[i].setVisibility(isFirst ? View.VISIBLE : View.GONE);
                }
            }
        }
    }

    private void setupStaticListeners() {
        // Nút quay lại
        binding.btnBackDetail.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        // Chỉnh chiều rộng ảnh gallery khớp với màn hình
        binding.scrollGallery.post(() -> {
            if (binding == null || !isAdded()) return;
            int width = binding.scrollGallery.getWidth();
            if (width > 0) {
                View[] galleryImages = {binding.ivGallery0, binding.ivGallery1, binding.ivGallery2, binding.ivGallery3, binding.ivGallery4};
                for (View img : galleryImages) {
                    if (img != null) {
                        ViewGroup.LayoutParams params = img.getLayoutParams();
                        params.width = width;
                        img.setLayoutParams(params);
                    }
                }
            }
        });

        // Nút lưu phòng
        if (binding.btnSaveDetail != null) {
            updateSaveButtonUi(isSaved, false);
            binding.btnSaveDetail.setOnClickListener(v -> {
                isSaved = !isSaved;
                updateSaveButtonUi(isSaved, true);
                if (currentRoomId > 0) {
                    toggleSaveRoom(currentRoomId, isSaved);
                }
            });
        }

        // Click thumbnail để cuộn gallery
        if (binding.cardThumb0 != null && binding.ivGallery0 != null) {
            binding.cardThumb0.setOnClickListener(v -> binding.scrollGallery.smoothScrollTo(binding.ivGallery0.getLeft(), 0));
        }
        if (binding.cardThumb1 != null && binding.ivGallery1 != null) {
            binding.cardThumb1.setOnClickListener(v -> binding.scrollGallery.smoothScrollTo(binding.ivGallery1.getLeft(), 0));
        }
        if (binding.cardThumb2 != null && binding.ivGallery2 != null) {
            binding.cardThumb2.setOnClickListener(v -> binding.scrollGallery.smoothScrollTo(binding.ivGallery2.getLeft(), 0));
        }
        if (binding.cardThumb3 != null && binding.ivGallery3 != null) {
            binding.cardThumb3.setOnClickListener(v -> binding.scrollGallery.smoothScrollTo(binding.ivGallery3.getLeft(), 0));
        }
        if (binding.cardThumb4 != null && binding.ivGallery4 != null) {
            binding.cardThumb4.setOnClickListener(v -> binding.scrollGallery.smoothScrollTo(binding.ivGallery4.getLeft(), 0));
        }

        // Chỉ đường Google Maps
        View.OnClickListener directionsListener = v -> {
            if (currentRoom == null) {
                Toast.makeText(requireContext(), "Đang tải thông tin phòng trọ...", Toast.LENGTH_SHORT).show();
                return;
            }
            com.avaroom.app.utils.RoomActionHelper.openGoogleMapsDirections(
                    requireContext(),
                    currentRoom.getLatitude(),
                    currentRoom.getLongitude(),
                    currentRoom.getAddress()
            );
        };
        if (binding.btnDirectionsRoom != null) {
            binding.btnDirectionsRoom.setOnClickListener(directionsListener);
        }
        if (binding.btnMapDirectionsOverlay != null) {
            binding.btnMapDirectionsOverlay.setOnClickListener(directionsListener);
        }

        // Gọi chủ trọ
        if (binding.btnCallHost != null) {
            binding.btnCallHost.setOnClickListener(v -> {
                String phone = currentRoom != null && currentRoom.getLandlord() != null
                        ? currentRoom.getLandlord().getPhoneNumber() : null;
                if (phone != null && !phone.trim().isEmpty()) {
                    startActivity(new android.content.Intent(android.content.Intent.ACTION_DIAL,
                            android.net.Uri.parse("tel:" + phone.trim())));
                } else {
                    Toast.makeText(requireContext(), "Chủ trọ chưa cập nhật số điện thoại", Toast.LENGTH_SHORT).show();
                }
            });
        }

        // Nhắn chủ trọ
        binding.btnChatHost.setOnClickListener(v -> startChatWithLandlord());

        if (binding.btnReportRoom != null) {
            binding.btnReportRoom.setOnClickListener(v -> showReportRoomDialog());
        }

        binding.btnViewReviews.setOnClickListener(v -> {
            if (currentRoomId <= 0) {
                Toast.makeText(requireContext(), "Không xác định được phòng", Toast.LENGTH_SHORT).show();
                return;
            }
            Bundle args = new Bundle();
            args.putLong("room_id", currentRoomId);
            if (currentRoom != null && currentRoom.getTitle() != null) {
                args.putString("room_title", currentRoom.getTitle());
            }
            Navigation.findNavController(v).navigate(R.id.action_roomDetail_to_reviews, args);
        });

        // Đặt lịch xem phòng
        binding.btnBookSchedule.setOnClickListener(v -> {
            if (hasBookedAppointment) {
                Toast.makeText(requireContext(), "Bạn đã gửi yêu cầu xem phòng rồi", Toast.LENGTH_SHORT).show();
                return;
            }
            Bundle args = new Bundle();
            if (currentRoomId > 0) args.putLong("room_id", currentRoomId);
            Navigation.findNavController(v).navigate(R.id.action_roomDetail_to_booking, args);
        });

        // So sánh với phòng khác
        if (binding.btnCompareDetail != null) {
            binding.btnCompareDetail.setOnClickListener(v -> {
                if (currentRoomId <= 0) {
                    Toast.makeText(requireContext(), "Không xác định được phòng hiện tại", Toast.LENGTH_SHORT).show();
                    return;
                }
                SelectRoomCompareBottomSheet sheet = SelectRoomCompareBottomSheet.newInstance(currentRoomId);
                sheet.setOnRoomSelectedListener(otherRoom -> {
                    if (!isAdded() || getView() == null || otherRoom == null) return;
                    Bundle args = new Bundle();
                    args.putLong(CompareRoomsFragment.ARG_ROOM_ID_1, currentRoomId);
                    args.putLong(CompareRoomsFragment.ARG_ROOM_ID_2, otherRoom.getId());
                    Navigation.findNavController(requireView())
                            .navigate(R.id.action_roomDetail_to_compare, args);
                });
                sheet.show(getChildFragmentManager(), "select_room_compare");
            });
        }

        // Trang thông tin chủ trọ
        binding.cardLandlordInfo.setOnClickListener(v -> {
            Bundle args = new Bundle();
            if (currentRoom != null && currentRoom.getLandlord() != null) {
                args.putLong("landlord_id", currentRoom.getLandlord().getId());
                args.putString("partner_name", currentRoom.getLandlord().getFullName());
            }
            Navigation.findNavController(v).navigate(R.id.action_roomDetail_to_landlordProfile, args);
        });
    }

    private void updateSaveButtonUi(boolean saved, boolean animate) {
        if (binding == null || binding.btnSaveDetail == null) return;

        if (binding.ivSaveHeart != null) {
            binding.ivSaveHeart.setImageResource(saved ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);
            if (animate) {
                binding.ivSaveHeart.animate()
                        .scaleX(1.3f)
                        .scaleY(1.3f)
                        .setDuration(120)
                        .withEndAction(() -> {
                            if (binding != null && binding.ivSaveHeart != null) {
                                binding.ivSaveHeart.animate()
                                        .scaleX(1.0f)
                                        .scaleY(1.0f)
                                        .setDuration(120)
                                        .start();
                            }
                        })
                        .start();
            }
        }
        binding.btnSaveDetail.setBackgroundResource(
                saved ? R.drawable.bg_btn_save_circle_active : R.drawable.bg_btn_save_circle
        );
    }

    private void startChatWithLandlord() {
        if (isOpeningChat) return;
        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập để nhắn tin", Toast.LENGTH_SHORT).show();
            return;
        }
        if (currentRoom == null) {
            Toast.makeText(requireContext(), "Đang tải thông tin phòng trọ...", Toast.LENGTH_SHORT).show();
            return;
        }
        long landlordId = (currentRoom.getLandlord() != null && currentRoom.getLandlord().getId() > 0)
                ? currentRoom.getLandlord().getId()
                : currentRoom.getLandlordId();
        if (landlordId <= 0) {
            Toast.makeText(requireContext(), "Không tìm thấy thông tin chủ trọ", Toast.LENGTH_SHORT).show();
            return;
        }

        isOpeningChat = true;
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("landlord_id", landlordId);
        if (currentRoomId > 0) body.put("room_id", currentRoomId);

        RetrofitClient.getApiService().createOrGetConversation(token, body)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        isOpeningChat = false;
                        if (!isAdded() || getView() == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            long convId = com.avaroom.app.utils.RoomActionHelper.parseLongId(
                                    response.body().getData().get("id"));
                            if (convId <= 0) {
                                Toast.makeText(requireContext(), "Không thể mở hội thoại", Toast.LENGTH_SHORT).show();
                                return;
                            }

                            Bundle args = new Bundle();
                            args.putLong("conversation_id", convId);
                            String landlordName = currentRoom.getLandlord() != null
                                    ? currentRoom.getLandlord().getFullName()
                                    : null;
                            String landlordPhone = currentRoom.getLandlord() != null
                                    ? currentRoom.getLandlord().getPhoneNumber()
                                    : null;
                            args.putString("partner_name", landlordName != null && !landlordName.isEmpty() ? landlordName : "Chủ trọ");
                            args.putString("partner_phone", landlordPhone != null ? landlordPhone : "");
                            args.putLong("room_id", currentRoom.getId());
                            args.putString("room_title", currentRoom.getTitle() != null ? currentRoom.getTitle() : "");
                            args.putString("room_price", currentRoom.getFormattedPrice());
                            args.putString("room_area", currentRoom.getFormattedArea());
                            args.putString("room_address", currentRoom.getAddress() != null ? currentRoom.getAddress() : "");
                            args.putString("room_thumbnail", currentRoom.getThumbnailUrl() != null ? currentRoom.getThumbnailUrl() : "");
                            androidx.navigation.NavController nav = Navigation.findNavController(requireView());
                            if (nav.getCurrentDestination() != null
                                    && nav.getCurrentDestination().getAction(R.id.action_roomDetail_to_chat) != null) {
                                nav.navigate(R.id.action_roomDetail_to_chat, args);
                            }
                        } else {
                            Toast.makeText(requireContext(), "Không thể mở hội thoại (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        isOpeningChat = false;
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private String formatFee(NumberFormat fmt, @Nullable Long val, String fallbackLabel) {
        if (val == null || val <= 0) return fallbackLabel;
        return fmt.format(val) + " đ ";
    }

    private void toggleSaveRoom(long roomId, boolean willSave) {
        com.avaroom.app.utils.RoomActionHelper.toggleSaveRoom(this, roomId, willSave, null, () -> {
            if (!isAdded() || binding == null) return;
            isSaved = !willSave;
            updateSaveButtonUi(isSaved, false);
        });
    }

    private void showReportRoomDialog() {
        if (!isAdded() || currentRoomId <= 0) return;
        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập để báo cáo tin đăng", Toast.LENGTH_SHORT).show();
            return;
        }

        final String[] reasonCodes = {
                "FAKE_POST", "SCAM_DEPOSIT", "INACCURATE_PHOTOS",
                "INCORRECT_PRICING", "HARASSMENT", "OTHER"
        };
        final String[] reasonLabels = {
                "Tin đăng giả / không có thật",
                "Dấu hiệu lừa đảo tiền cọc",
                "Ảnh không đúng thực tế",
                "Giá phòng / điện nước sai lệch",
                "Quấy rối / nội dung không phù hợp",
                "Lý do khác"
        };
        final int[] selectedIndex = {0};

        android.widget.EditText etDesc = new android.widget.EditText(requireContext());
        etDesc.setHint("Nhập mô tả chi tiết (tối thiểu 5 ký tự)...");
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        etDesc.setPadding(pad, pad, pad, pad);

        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(requireContext())
                .setTitle("Báo cáo tin đăng vi phạm")
                .setSingleChoiceItems(reasonLabels, 0, (d, which) -> selectedIndex[0] = which)
                .setView(etDesc)
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Gửi báo cáo", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(btn -> {
            String desc = etDesc.getText() != null ? etDesc.getText().toString().trim() : "";
            if (desc.length() < 5) {
                etDesc.setError("Vui lòng mô tả ít nhất 5 ký tự");
                return;
            }
            if (desc.length() > 1000) {
                etDesc.setError("Mô tả tối đa 1000 ký tự");
                return;
            }
            btn.setEnabled(false);

            java.util.Map<String, Object> body = new java.util.HashMap<>();
            body.put("reported_room_id", currentRoomId);
            body.put("reason", reasonCodes[selectedIndex[0]]);
            body.put("description", desc);

            RetrofitClient.getApiService().createReport(token, body).enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                @Override
                public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                       @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                    if (!isAdded() || binding == null) return;
                    if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                        dialog.dismiss();
                        Toast.makeText(requireContext(), "Đã gửi báo cáo vi phạm. Cảm ơn bạn!", Toast.LENGTH_SHORT).show();
                    } else {
                        btn.setEnabled(true);
                        String msg = response.body() != null && response.body().getMessage() != null
                                ? response.body().getMessage()
                                : "Không thể gửi báo cáo (" + response.code() + ")";
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                    }
                }

                @Override
                public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                    if (!isAdded() || binding == null) return;
                    btn.setEnabled(true);
                    Toast.makeText(requireContext(), "Lỗi kết nối khi gửi báo cáo", Toast.LENGTH_SHORT).show();
                }
            });
        }));
        dialog.show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        isOpeningChat = false;
        binding = null;
    }
}
