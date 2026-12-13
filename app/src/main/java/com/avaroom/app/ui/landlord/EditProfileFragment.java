package com.avaroom.app.ui.landlord;

import android.app.AlertDialog;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.LandlordProfileResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentEditProfileBinding;
import com.avaroom.app.ui.ekyc.EkycFragment;
import com.avaroom.app.utils.TokenManager;
import com.bumptech.glide.Glide;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class EditProfileFragment extends Fragment {

    private FragmentEditProfileBinding binding;
    private String currentAvatarUrl = "";
    private String currentBankName = "";
    private String currentBankNumber = "";
    private String currentBankHolder = "";
    private boolean isCccdVerified = false;

    private final ActivityResultLauncher<String> avatarPicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            this::handlePickedAvatar
    );

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentEditProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnBackEditProfile.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        binding.btnHeaderNotifications.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_editProfile_to_notifications));

        binding.btnChangeAvatar.setOnClickListener(v -> avatarPicker.launch("image/*"));
        binding.btnUpdateCccd.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putBoolean(EkycFragment.ARG_UPDATE_MODE, true);
            Navigation.findNavController(v).navigate(R.id.action_editProfile_to_ekyc, args);
        });

        binding.btnToggleEditInfo.setOnClickListener(v -> {
            binding.etPhoneNumber.requestFocus();
            binding.etPhoneNumber.setSelection(binding.etPhoneNumber.getText().length());
            Toast.makeText(requireContext(),
                    isCccdVerified ? "Bạn có thể chỉnh sửa số điện thoại và địa chỉ" : "Bạn có thể chỉnh sửa thông tin cá nhân",
                    Toast.LENGTH_SHORT).show();
        });

        binding.btnBankHelp.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                .setTitle("Tài khoản nhận cọc")
                .setMessage("Tiền cọc giữ phòng từ sinh viên sẽ được chuyển về tài khoản ngân hàng mặc định sau khi hợp đồng được xác nhận.")
                .setPositiveButton("Đã hiểu", null)
                .show());

        binding.btnChangeBankAccount.setOnClickListener(v -> showEditBankDialog());

        binding.btnChangePassword.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_editProfile_to_changePassword));

        binding.btnSaveLandlordProfile.setOnClickListener(this::saveProfile);
        binding.btnDeleteLandlordAccount.setOnClickListener(v -> TokenManager.confirmAndDeleteAccount(this));
    }

    @Override
    public void onResume() {
        super.onResume();
        loadProfile();
    }

    private void loadProfile() {
        String token = TokenManager.getToken(requireContext());
        if (token == null) return;

        RetrofitClient.getApiService().getLandlordProfile(token)
                .enqueue(new Callback<ApiResponse<LandlordProfileResponse>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<LandlordProfileResponse>> call,
                                           @NonNull Response<ApiResponse<LandlordProfileResponse>> response) {
                        if (!isAdded() || binding == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                && response.body().getData() != null) {
                            bindProfile(response.body().getData());
                        } else {
                            applyCachedProfileFallback();
                            Toast.makeText(requireContext(), "Không thể tải hồ sơ (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<LandlordProfileResponse>> call, @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        applyCachedProfileFallback();
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void applyCachedProfileFallback() {
        String cachedName = nonNull(TokenManager.getUserName(requireContext()));
        String cachedEmail = nonNull(TokenManager.getUserEmail(requireContext()));
        if (!cachedName.isEmpty()) {
            binding.tvEditProfileName.setText(cachedName);
            if (binding.etFullName.getText().toString().trim().isEmpty()) {
                binding.etFullName.setText(cachedName);
            }
        }
        if (!cachedEmail.isEmpty()) {
            binding.etEmail.setText(cachedEmail);
        }
        bindBankCard(cachedName);
    }

    private void bindProfile(LandlordProfileResponse p) {
        currentAvatarUrl = nonNull(p.getAvatarUrl());
        currentBankName = nonNull(p.getBankName());
        currentBankNumber = nonNull(p.getBankAccountNumber());
        currentBankHolder = nonNull(p.getBankAccountHolder());
        isCccdVerified = p.hasCccdInfo();

        if (!currentAvatarUrl.isEmpty()) {
            binding.ivEditAvatar.setPadding(0, 0, 0, 0);
            binding.ivEditAvatar.setColorFilter(null);
            Glide.with(this).load(currentAvatarUrl).circleCrop().into(binding.ivEditAvatar);
        }

        String displayName = nonNull(p.getFullName());
        binding.tvEditProfileName.setText(displayName);
        binding.tvEditProfileCode.setText("Mã định danh chủ trọ: #AVR-" + p.getId());

        binding.etFullName.setText(displayName);
        binding.etFullName.setEnabled(!isCccdVerified);
        binding.etFullName.setFocusable(!isCccdVerified);
        binding.etFullName.setFocusableInTouchMode(!isCccdVerified);
        binding.tvCccdLockHint.setVisibility(isCccdVerified ? View.VISIBLE : View.GONE);

        binding.etPhoneNumber.setText(nonNull(p.getPhoneNumber()));
        binding.etEmail.setText(nonNull(p.getEmail()));

        String address = nonNull(p.getContactAddress());
        if (address.isEmpty()) {
            address = nonNull(p.getPlaceOfResidence());
        }
        binding.etContactAddress.setText(address);

        binding.tvEditProfileVerified.setText(isCccdVerified
                ? "Chủ trọ đã Xác thực CCCD"
                : "Chưa xác thực CCCD • Bấm để xác thực");
        if (isCccdVerified) {
            binding.ivVerifiedIcon.clearColorFilter();
            binding.ivVerifiedIcon.setAlpha(1f);
        } else {
            binding.ivVerifiedIcon.setColorFilter(ContextCompat.getColor(requireContext(), R.color.text_muted));
            binding.ivVerifiedIcon.setAlpha(0.75f);
        }

        bindBankCard(displayName);
    }

    private void bindBankCard(String fallbackHolderName) {
        if (!currentBankName.isEmpty() && !currentBankNumber.isEmpty()) {
            binding.tvBankName.setText(currentBankName);
            binding.tvBankAccountNumber.setText(maskAccountNumber(currentBankNumber));
            binding.tvBankHolderName.setText((currentBankHolder.isEmpty() ? fallbackHolderName : currentBankHolder).toUpperCase(Locale.ROOT));
            binding.tvBankDefaultBadge.setVisibility(View.VISIBLE);
            binding.tvBankEscrowStatus.setText("Đã liên kết ví ký quỹ");
        } else {
            binding.tvBankName.setText("Chưa liên kết ngân hàng");
            binding.tvBankAccountNumber.setText("Bấm nút bên dưới để thêm tài khoản");
            binding.tvBankHolderName.setText(fallbackHolderName.isEmpty()
                    ? "CHƯA CẬP NHẬT"
                    : fallbackHolderName.toUpperCase(Locale.ROOT));
            binding.tvBankDefaultBadge.setVisibility(View.GONE);
            binding.tvBankEscrowStatus.setText("Chưa liên kết ví");
        }
    }

    private void showEditBankDialog() {
        Context ctx = requireContext();
        float d = ctx.getResources().getDisplayMetrics().density;
        int pad = Math.round(16 * d);

        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad, Math.round(8 * d), pad, 0);

        EditText etBankName = new EditText(ctx);
        etBankName.setHint("Ngân hàng & Chi nhánh (VD: BIDV - Hà Thành)");
        etBankName.setText(currentBankName);
        container.addView(etBankName);

        EditText etAccountNumber = new EditText(ctx);
        etAccountNumber.setHint("Số tài khoản nhận cọc");
        etAccountNumber.setText(currentBankNumber);
        container.addView(etAccountNumber);

        EditText etHolderName = new EditText(ctx);
        etHolderName.setHint("Tên chủ tài khoản (viết không dấu)");
        etHolderName.setText(currentBankHolder.isEmpty() ? binding.etFullName.getText().toString().trim() : currentBankHolder);
        container.addView(etHolderName);

        new AlertDialog.Builder(ctx)
                .setTitle("Thay đổi tài khoản thụ hưởng")
                .setView(container)
                .setPositiveButton("Lưu", (dialog, which) -> {
                    String name = etBankName.getText().toString().trim();
                    String number = etAccountNumber.getText().toString().trim();
                    String holder = etHolderName.getText().toString().trim();
                    if (name.isEmpty() || number.isEmpty()) {
                        Toast.makeText(ctx, "Vui lòng nhập tên ngân hàng và số tài khoản", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    saveBankAccountToServer(name, number, holder);
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void saveBankAccountToServer(String bankName, String bankNumber, String bankHolder) {
        String token = TokenManager.getToken(requireContext());
        if (token == null) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập lại", Toast.LENGTH_SHORT).show();
            return;
        }
        Map<String, Object> body = new HashMap<>();
        body.put("bank_name", bankName);
        body.put("bank_account_number", bankNumber);
        body.put("bank_account_holder", bankHolder);

        RetrofitClient.getApiService().updateLandlordProfile(token, body)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded() || binding == null) return;
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            currentBankName = bankName;
                            currentBankNumber = bankNumber;
                            currentBankHolder = bankHolder;
                            bindBankCard(binding.etFullName.getText().toString().trim());
                            Toast.makeText(requireContext(), "Đã cập nhật tài khoản nhận cọc", Toast.LENGTH_SHORT).show();
                        } else {
                            String msg = (response.body() != null && response.body().getMessage() != null)
                                    ? response.body().getMessage()
                                    : "Lưu tài khoản thất bại (" + response.code() + ")";
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void handlePickedAvatar(@Nullable Uri uri) {
        if (uri == null || !isAdded() || binding == null) return;
        binding.ivEditAvatar.setPadding(0, 0, 0, 0);
        binding.ivEditAvatar.setColorFilter(null);
        Glide.with(this).load(uri).circleCrop().into(binding.ivEditAvatar);

        String token = TokenManager.getToken(requireContext());
        if (token == null) return;

        try (InputStream in = requireContext().getContentResolver().openInputStream(uri)) {
            if (in == null) return;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) != -1) {
                out.write(buf, 0, len);
            }
            RequestBody reqFile = RequestBody.create(MediaType.parse("image/jpeg"), out.toByteArray());
            MultipartBody.Part part = MultipartBody.Part.createFormData("images", "avatar.jpg", reqFile);

            RetrofitClient.getApiService().uploadRoomImages(token, Collections.singletonList(part))
                    .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                        @Override
                        public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                               @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                            if (!isAdded() || binding == null) return;
                            if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                                Object urls = response.body().getData().get("urls");
                                if (urls instanceof List && !((List<?>) urls).isEmpty()) {
                                    currentAvatarUrl = String.valueOf(((List<?>) urls).get(0));
                                    Toast.makeText(requireContext(), "Đã tải ảnh đại diện, bấm Lưu thay đổi để áp dụng", Toast.LENGTH_SHORT).show();
                                }
                            }
                        }

                        @Override
                        public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                            if (!isAdded()) return;
                            Toast.makeText(requireContext(), "Tải ảnh đại diện thất bại", Toast.LENGTH_SHORT).show();
                        }
                    });
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Không đọc được ảnh đã chọn", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveProfile(View navView) {
        String token = TokenManager.getToken(requireContext());
        if (token == null) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập lại", Toast.LENGTH_SHORT).show();
            return;
        }

        String fullName = binding.etFullName.getText().toString().trim();
        String phone = binding.etPhoneNumber.getText().toString().trim();
        String contactAddress = binding.etContactAddress.getText().toString().trim();

        if (fullName.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng nhập họ và tên", Toast.LENGTH_SHORT).show();
            return;
        }

        binding.btnSaveLandlordProfile.setEnabled(false);

        Map<String, Object> body = new HashMap<>();
        body.put("full_name", fullName);
        if (!phone.isEmpty()) {
            body.put("phone_number", phone);
        }
        body.put("contact_address", contactAddress);
        if (!currentAvatarUrl.isEmpty()) {
            body.put("avatar_url", currentAvatarUrl);
        }
        if (!currentBankName.isEmpty()) {
            body.put("bank_name", currentBankName);
        }
        if (!currentBankNumber.isEmpty()) {
            body.put("bank_account_number", currentBankNumber);
        }
        if (!currentBankHolder.isEmpty()) {
            body.put("bank_account_holder", currentBankHolder);
        }

        RetrofitClient.getApiService().updateLandlordProfile(token, body)
                .enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                           @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                        if (!isAdded() || binding == null) return;
                        binding.btnSaveLandlordProfile.setEnabled(true);
                        if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                            TokenManager.updateUserProfile(requireContext(), fullName, null);
                            Toast.makeText(requireContext(), "Cập nhật hồ sơ chủ trọ thành công!", Toast.LENGTH_SHORT).show();
                            Navigation.findNavController(navView).navigateUp();
                        } else {
                            String msg = (response.body() != null && response.body().getMessage() != null)
                                    ? response.body().getMessage()
                                    : "Cập nhật thất bại (" + response.code() + ")";
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call, @NonNull Throwable t) {
                        if (!isAdded() || binding == null) return;
                        binding.btnSaveLandlordProfile.setEnabled(true);
                        Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private static String maskAccountNumber(String raw) {
        if (raw.length() <= 6) return raw;
        return raw.substring(0, 6) + "******";
    }

    private static String nonNull(@Nullable String val) {
        return val != null ? val.trim() : "";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
