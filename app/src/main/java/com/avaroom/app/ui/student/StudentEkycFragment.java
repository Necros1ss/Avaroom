package com.avaroom.app.ui.student;

import android.Manifest;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.databinding.FragmentStudentEkycBinding;
import com.avaroom.app.utils.CropOverlayView;
import com.avaroom.app.utils.ImageCompressUtils;
import com.avaroom.app.utils.TokenManager;

import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.Map;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

public class StudentEkycFragment extends Fragment {

    private static final String STATE_STUDENT_PHOTO_PATH = "state_student_photo_path";

    private FragmentStudentEkycBinding binding;
    private File photoFile;
    private AlertDialog loadingDialog;

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!isAdded()) return;
                if (granted) {
                    launchCamera();
                } else {
                    Toast.makeText(requireContext(), "Cần cấp quyền Camera để chụp thẻ sinh viên", Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (!isAdded() || binding == null) return;
                if (success && photoFile != null && photoFile.exists() && photoFile.length() > 0) {
                    final String path = photoFile.getAbsolutePath();
                    ImageCompressUtils.runAsync(() -> {
                        Bitmap bitmap = ImageCompressUtils.decodeRotatedBitmap(path, 1600);
                        new Handler(Looper.getMainLooper()).post(() -> {
                            if (!isAdded() || binding == null) return;
                            if (bitmap != null) {
                                showCropDialog(bitmap);
                            } else {
                                Toast.makeText(requireContext(), "Không đọc được ảnh vừa chụp", Toast.LENGTH_SHORT).show();
                            }
                        });
                    });
                }
            });

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            String savedPath = savedInstanceState.getString(STATE_STUDENT_PHOTO_PATH);
            if (savedPath != null && !savedPath.isEmpty()) {
                photoFile = new File(savedPath);
            }
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (photoFile != null) {
            outState.putString(STATE_STUDENT_PHOTO_PATH, photoFile.getAbsolutePath());
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentStudentEkycBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (binding.btnBackEkyc != null) {
            binding.btnBackEkyc.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        }

        View cardPersonalInfo = view.findViewById(R.id.card_personal_info);
        if (cardPersonalInfo != null) {
            cardPersonalInfo.setOnClickListener(v ->
                    Navigation.findNavController(v).navigate(R.id.action_studentEkyc_to_editProfile));
        }

        if (binding.btnUpdateStudentCard != null) {
            binding.btnUpdateStudentCard.setOnClickListener(v -> startStudentCardCapture());
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        loadStudentProfile();
    }

    private void loadStudentProfile() {
        if (binding == null) return;
        binding.tvStudentName.setText("Đang tải hồ sơ...");
        binding.tvStudentSchool.setText("Thông tin học tập chưa cập nhật");
        binding.tvStudentCode.setText("MSSV: —");
        binding.tvPersonalName.setText("Chưa cập nhật");
        binding.tvPersonalStudentCode.setText("—");
        binding.tvPersonalEmail.setText("Chưa cập nhật");
        binding.tvPersonalPhone.setText("Chưa cập nhật");
        binding.tvPersonalAcademicYear.setText("Chưa cập nhật");

        String token = TokenManager.getToken(requireContext());
        if (token == null) {
            binding.tvStudentName.setText("Chưa đăng nhập");
            binding.tvStudentSchool.setText("Thông tin học tập chưa cập nhật");
            binding.tvStudentCode.setText("MSSV: —");
            binding.tvPersonalName.setText("—");
            return;
        }

        String cachedName = TokenManager.getUserName(requireContext());
        if (cachedName != null && !cachedName.trim().isEmpty()) {
            binding.tvStudentName.setText(cachedName);
            binding.tvPersonalName.setText(cachedName.toUpperCase(java.util.Locale.getDefault()));
        }

        RetrofitClient.getApiService().getMe(token)
                .enqueue(new retrofit2.Callback<ApiResponse<Map<String, Object>>>() {
                    @Override
                    public void onResponse(
                            @NonNull retrofit2.Call<ApiResponse<Map<String, Object>>> call,
                            @NonNull retrofit2.Response<ApiResponse<Map<String, Object>>> response) {
                        if (binding == null || !isAdded()) return;

                        if (!response.isSuccessful() || response.body() == null
                                || !response.body().isSuccess() || response.body().getData() == null) {
                            Toast.makeText(requireContext(),
                                    "Không thể tải hồ sơ sinh viên (" + response.code() + ")",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }

                        Map<String, Object> data = response.body().getData();
                        String fullName = stringValue(data.get("full_name"));
                        if (!fullName.isEmpty()) {
                            binding.tvStudentName.setText(fullName);
                            binding.tvPersonalName.setText(fullName.toUpperCase(java.util.Locale.getDefault()));
                        }
                        String email = stringValue(data.get("email"));
                        if (email.isEmpty()) {
                            String cached = TokenManager.getUserEmail(requireContext());
                            email = cached != null ? cached.trim() : "";
                        }
                        binding.tvPersonalEmail.setText(valueOrPlaceholder(email));
                        binding.tvPersonalPhone.setText(valueOrPlaceholder(stringValue(data.get("phone_number"))));

                        Object rawProfile = data.get("studentProfile");
                        Map<?, ?> studentProfile = rawProfile instanceof Map
                                ? (Map<?, ?>) rawProfile : null;
                        String academicYear = studentProfile == null
                                ? "" : stringValue(studentProfile.get("academic_year"));
                        String studentCode = studentProfile == null
                                ? "" : stringValue(studentProfile.get("student_code"));

                        binding.tvEkycStep1Desc.setText(email.isEmpty()
                                ? "Tài khoản sinh viên đã xác thực"
                                : email + " • Tài khoản đã xác thực");
                        binding.tvEkycStep2Desc.setText(studentCode.isEmpty()
                                ? "Chụp ảnh mặt trước thẻ sinh viên để hoàn tất xác thực."
                                : "Thẻ sinh viên MSSV " + studentCode
                                + (academicYear.isEmpty() ? "" : " • Khóa " + academicYear)
                                + " đã được ghi nhận.");

                        binding.tvStudentSchool.setText(academicYear.isEmpty()
                                ? "Thông tin học tập chưa cập nhật"
                                : "Niên khóa: " + academicYear);
                        binding.tvStudentCode.setText(studentCode.isEmpty()
                                ? "MSSV: —" : "MSSV: " + studentCode);
                        binding.tvPersonalStudentCode.setText(valueOrPlaceholder(studentCode));
                        binding.tvPersonalAcademicYear.setText(valueOrPlaceholder(academicYear));
                    }

                    @Override
                    public void onFailure(
                            @NonNull retrofit2.Call<ApiResponse<Map<String, Object>>> call,
                            @NonNull Throwable error) {
                        if (!isAdded() || binding == null) return;
                        Toast.makeText(requireContext(),
                                "Lỗi tải hồ sơ sinh viên: " + error.getMessage(),
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private String stringValue(Object value) {
        return value instanceof String ? ((String) value).trim() : "";
    }

    private String valueOrPlaceholder(String value) {
        return value == null || value.trim().isEmpty() ? "Chưa cập nhật" : value;
    }

    private void startStudentCardCapture() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            launchCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchCamera() {
        try {
            File dir = requireContext().getExternalFilesDir(Environment.DIRECTORY_PICTURES);
            if (dir == null) {
                Toast.makeText(requireContext(), "Không truy cập được bộ nhớ lưu ảnh", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!dir.exists() && !dir.mkdirs()) {
                Toast.makeText(requireContext(), "Không thể tạo thư mục lưu ảnh", Toast.LENGTH_SHORT).show();
                return;
            }
            photoFile = File.createTempFile("student_card_", ".jpg", dir);
            Uri uri = FileProvider.getUriForFile(
                    requireContext(),
                    requireContext().getPackageName() + ".fileprovider",
                    photoFile);
            takePictureLauncher.launch(uri);
        } catch (IOException e) {
            Toast.makeText(requireContext(), "Không thể mở camera: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void showCropDialog(@NonNull Bitmap sourceBitmap) {
        if (!isAdded()) return;
        CropOverlayView.showCropDialog(
                requireContext(),
                sourceBitmap,
                "Khoanh vùng thẻ sinh viên",
                this::launchCamera,
                this::extractStudentCardInfo
        );
    }

    private void extractStudentCardInfo(@NonNull Bitmap croppedBitmap) {
        if (!isAdded()) return;

        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập để xác thực thẻ sinh viên", Toast.LENGTH_SHORT).show();
            return;
        }

        if (loadingDialog != null && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }
        loadingDialog = new AlertDialog.Builder(requireContext())
                .setMessage("Đang xác thực thẻ sinh viên với hệ thống...")
                .setView(new ProgressBar(requireContext()))
                .setCancelable(false)
                .create();
        loadingDialog.show();

        ImageCompressUtils.runAsync(() -> {
            byte[] jpegBytes = ImageCompressUtils.compressBitmapToJpeg(croppedBitmap, 1600, 80, 950 * 1024);
            new Handler(Looper.getMainLooper()).post(() -> {
                if (!isAdded() || binding == null) return;
                if (jpegBytes == null || jpegBytes.length == 0) {
                    if (loadingDialog != null && loadingDialog.isShowing()) loadingDialog.dismiss();
                    Toast.makeText(requireContext(), "Không thể xử lý ảnh thẻ sinh viên. Vui lòng chụp lại.", Toast.LENGTH_LONG).show();
                    return;
                }

                RequestBody reqBody = RequestBody.create(jpegBytes, MediaType.parse("image/jpeg"));
                MultipartBody.Part part = MultipartBody.Part.createFormData("card", "student_card.jpg", reqBody);

                RetrofitClient.getApiService().uploadStudentEkyc(token, part)
                        .enqueue(new retrofit2.Callback<com.avaroom.app.data.model.response.ApiResponse<java.util.Map<String, Object>>>() {
                            @Override
                            public void onResponse(@NonNull retrofit2.Call<com.avaroom.app.data.model.response.ApiResponse<java.util.Map<String, Object>>> call,
                                                   @NonNull retrofit2.Response<com.avaroom.app.data.model.response.ApiResponse<java.util.Map<String, Object>>> response) {
                                if (!isAdded() || binding == null) return;
                                if (loadingDialog != null && loadingDialog.isShowing()) loadingDialog.dismiss();

                                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()
                                        && response.body().getData() != null) {
                                    java.util.Map<String, Object> d = response.body().getData();
                                    String name = d.get("full_name") != null ? String.valueOf(d.get("full_name")) : "—";
                                    String code = d.get("student_code") != null ? String.valueOf(d.get("student_code")) : "—";
                                    String uni = d.get("university") != null ? String.valueOf(d.get("university")) : "—";
                                    String year = d.get("academic_year") != null ? String.valueOf(d.get("academic_year")) : "—";

                                    if (!"—".equals(name) && !name.trim().isEmpty()) {
                                        TokenManager.updateUserProfile(requireContext(), name.trim(), null);
                                    }
                                    loadStudentProfile();
                                    new AlertDialog.Builder(requireContext())
                                            .setTitle("Xác thực thẻ sinh viên thành công")
                                            .setMessage("Họ và tên: " + name + "\nMSSV: " + code
                                                    + "\nTrường: " + uni + "\nKhóa: " + year)
                                            .setPositiveButton("Đóng", null)
                                            .show();
                                } else {
                                    String msg = parseErrorMessage(response);
                                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
                                }
                            }

                            @Override
                            public void onFailure(@NonNull retrofit2.Call<com.avaroom.app.data.model.response.ApiResponse<java.util.Map<String, Object>>> call,
                                                  @NonNull Throwable t) {
                                if (!isAdded() || binding == null) return;
                                if (loadingDialog != null && loadingDialog.isShowing()) loadingDialog.dismiss();
                                Toast.makeText(requireContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                            }
                        });
            });
        });
    }

    private String parseErrorMessage(@NonNull retrofit2.Response<?> response) {
        if (response.body() instanceof ApiResponse<?>) {
            String msg = ((ApiResponse<?>) response.body()).getMessage();
            if (msg != null && !msg.trim().isEmpty()) return msg;
        }
        try {
            if (response.errorBody() != null) {
                String raw = response.errorBody().string();
                JSONObject obj = new JSONObject(raw);
                String msg = obj.optString("message", "");
                if (!msg.trim().isEmpty()) return msg;
            }
        } catch (Exception ignored) {}
        return "Không thể xác thực thẻ sinh viên (" + response.code() + ")";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (loadingDialog != null && loadingDialog.isShowing()) {
            loadingDialog.dismiss();
        }
        loadingDialog = null;
        binding = null;
    }
}
