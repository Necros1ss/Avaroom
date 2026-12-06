package com.avaroom.app.ui.student;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.avaroom.app.R;
import com.avaroom.app.data.model.response.RoommatePost;
import com.avaroom.app.databinding.FragmentCreateRoommatePostBinding;
import com.avaroom.app.utils.TokenManager;
import com.google.android.material.chip.Chip;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;

/**
 * Màn hình tạo / chỉnh sửa tin tìm bạn ở ghép (UI + validation + trả kết quả về StudentAccountFragment).
 */
public class CreateRoommatePostFragment extends Fragment {

    public static final String RESULT_KEY = "roommate_post_result";

    private FragmentCreateRoommatePostBinding binding;
    private RoommatePostViewModel viewModel;
    @Nullable
    private RoommatePost editingPost;
    private long roomId = -1L;
    private String roomTitle = "Phòng đang thuê";
    private String roomAddress = "";
    private long roomPrice = 0L;
    private int neededCount = 1;
    private static final int MIN_NEEDED = 1;
    private static final int MAX_NEEDED = 4;

    private String selectedMoveInDate = "";
    private boolean userEditedPrice = false;
    private boolean isUpdatingPriceProgrammatically = false;
    private boolean isEditMode = false;
    private boolean isSubmitting = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCreateRoommatePostBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(requireActivity()).get(RoommatePostViewModel.class);
        readArguments();
        bindFixedRoomInfo();
        setupStepperAndPrice();
        setupDatePicker();
        preFillIfEditMode();

        binding.btnBackRoommatePost.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        binding.btnSubmitRoommatePost.setOnClickListener(v -> handleSubmit(v));
    }

    private void readArguments() {
        Bundle args = getArguments();
        if (args == null) return;
        roomId = args.getLong("room_id", -1L);
        roomTitle = args.getString("room_title", "Phòng đang thuê");
        roomAddress = args.getString("room_address", "");
        roomPrice = args.getLong("room_price", 0L);
        isEditMode = args.getBoolean("is_edit_mode", false);
    }

    private void bindFixedRoomInfo() {
        NumberFormat nf = NumberFormat.getNumberInstance(new Locale("vi", "VN"));
        binding.tvFixedRoomTitle.setText(roomTitle);
        binding.tvFixedRoomAddress.setText(roomAddress.isEmpty() ? "Đang cập nhật địa chỉ" : roomAddress);
        binding.tvFixedRoomPrice.setText("Tổng giá phòng: " + nf.format(roomPrice) + " đ/tháng");

        if (isEditMode) {
            binding.tvRoommateHeaderTitle.setText("Chỉnh sửa tin ở ghép");
            binding.btnSubmitRoommatePost.setText("Cập nhật tin");
        }
    }

    private void setupStepperAndPrice() {
        binding.etSharePrice.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (!isUpdatingPriceProgrammatically) {
                    userEditedPrice = true;
                }
            }
        });

        updateSuggestedPrice();

        binding.btnMinusCount.setOnClickListener(v -> {
            if (neededCount > MIN_NEEDED) {
                neededCount--;
                binding.tvNeededCount.setText(String.valueOf(neededCount));
                updateSuggestedPrice();
            }
        });

        binding.btnPlusCount.setOnClickListener(v -> {
            if (neededCount < MAX_NEEDED) {
                neededCount++;
                binding.tvNeededCount.setText(String.valueOf(neededCount));
                updateSuggestedPrice();
            }
        });
    }

    private void updateSuggestedPrice() {
        int totalPeople = neededCount + 1;
        binding.tvSharePriceHint.setText("Gợi ý chia đều cho " + totalPeople + " người ở (bạn + " + neededCount + " bạn mới)");
        if (!userEditedPrice && roomPrice > 0) {
            long suggested = Math.round((double) roomPrice / totalPeople);
            isUpdatingPriceProgrammatically = true;
            binding.etSharePrice.setText(String.valueOf(suggested));
            isUpdatingPriceProgrammatically = false;
        }
    }

    private void setupDatePicker() {
        Calendar tomorrow = Calendar.getInstance();
        tomorrow.add(Calendar.DAY_OF_MONTH, 1);
        selectedMoveInDate = String.format(Locale.US, "%04d-%02d-%02d",
                tomorrow.get(Calendar.YEAR), tomorrow.get(Calendar.MONTH) + 1, tomorrow.get(Calendar.DAY_OF_MONTH));
        binding.tvMoveInDate.setText("📅 " + formatDisplayDate(selectedMoveInDate));

        binding.tvMoveInDate.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            DatePickerDialog picker = new DatePickerDialog(requireContext(), (dp, year, month, day) -> {
                selectedMoveInDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day);
                binding.tvMoveInDate.setText("📅 " + formatDisplayDate(selectedMoveInDate));
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
            picker.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
            picker.show();
        });
    }

    private void preFillIfEditMode() {
        if (!isEditMode || viewModel == null) return;
        editingPost = viewModel.getCachedActivePost(roomId);
        if (editingPost == null) return;

        neededCount = Math.max(MIN_NEEDED, Math.min(MAX_NEEDED, editingPost.getNeededCount()));
        binding.tvNeededCount.setText(String.valueOf(neededCount));

        long savedSharePrice = editingPost.getPricePerPerson();
        if (savedSharePrice > 0) {
            userEditedPrice = true;
            isUpdatingPriceProgrammatically = true;
            binding.etSharePrice.setText(String.valueOf(savedSharePrice));
            isUpdatingPriceProgrammatically = false;
        }

        String savedDate = editingPost.getMoveInDate() != null ? editingPost.getMoveInDate() : "";
        if (!savedDate.isEmpty()) {
            selectedMoveInDate = savedDate;
            binding.tvMoveInDate.setText("📅 " + formatDisplayDate(savedDate));
        }

        String gender = editingPost.getGenderPreference() != null ? editingPost.getGenderPreference() : "ANY";
        if ("MALE".equals(gender)) binding.chipGenderMale.setChecked(true);
        else if ("FEMALE".equals(gender)) binding.chipGenderFemale.setChecked(true);
        else binding.chipGenderAny.setChecked(true);

        if (editingPost.getLifestyleTags() != null) {
            for (int i = 0; i < binding.chipGroupHabits.getChildCount(); i++) {
                View child = binding.chipGroupHabits.getChildAt(i);
                if (child instanceof Chip) {
                    ((Chip) child).setChecked(editingPost.getLifestyleTags().contains(((Chip) child).getText().toString()));
                }
            }
        }

        binding.etRoommateDescription.setText(editingPost.getDescription() != null ? editingPost.getDescription() : "");
    }

    private void handleSubmit(View v) {
        if (isSubmitting) return;

        String priceRaw = binding.etSharePrice.getText() != null
                ? binding.etSharePrice.getText().toString().replaceAll("[^0-9]", "") : "";
        if (priceRaw.isEmpty()) {
            binding.etSharePrice.setError("Vui lòng nhập chi phí chia mỗi người");
            binding.etSharePrice.requestFocus();
            return;
        }

        long sharePrice;
        try {
            sharePrice = Long.parseLong(priceRaw);
        } catch (NumberFormatException e) {
            binding.etSharePrice.setError("Chi phí không hợp lệ");
            return;
        }
        if (sharePrice <= 0) {
            binding.etSharePrice.setError("Chi phí phải lớn hơn 0");
            return;
        }
        if (roomPrice > 0 && sharePrice > roomPrice) {
            binding.etSharePrice.setError("Chi phí chia không được vượt quá tổng giá phòng");
            return;
        }

        String gender = getSelectedGender();
        if (gender == null) {
            Toast.makeText(requireContext(), "Vui lòng chọn giới tính ưu tiên", Toast.LENGTH_SHORT).show();
            return;
        }

        ArrayList<String> selectedHabits = new ArrayList<>();
        for (int i = 0; i < binding.chipGroupHabits.getChildCount(); i++) {
            View child = binding.chipGroupHabits.getChildAt(i);
            if (child instanceof Chip && ((Chip) child).isChecked()) {
                selectedHabits.add(((Chip) child).getText().toString());
            }
        }

        String desc = binding.etRoommateDescription.getText() != null
                ? binding.etRoommateDescription.getText().toString().trim() : "";
        if (desc.isEmpty()) {
            desc = "Tìm " + neededCount + " bạn ở ghép phòng " + roomTitle + ", chia đều chi phí.";
        }
        String autoTitle = "Tìm " + neededCount + " bạn ở ghép - " + roomTitle;

        String token = TokenManager.getToken(requireContext());
        if (token == null || token.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng đăng nhập lại", Toast.LENGTH_SHORT).show();
            return;
        }

        setSubmittingState(true);

        RoommatePost post = new RoommatePost();
        if (isEditMode && editingPost != null) {
            post.setId(editingPost.getId());
        }
        post.setRentedRoomId(roomId);
        post.setHostUserId(TokenManager.getUserId(requireContext()));
        post.setTitle(autoTitle);
        post.setNeededCount(neededCount);
        post.setPricePerPerson(sharePrice);
        post.setGenderPreference(gender);
        post.setLifestyleTags(selectedHabits);
        post.setMoveInDate(selectedMoveInDate);
        post.setDescription(desc);

        RoommatePostViewModel.ActionCallback callback = new RoommatePostViewModel.ActionCallback() {
            @Override
            public void onSuccess(@Nullable RoommatePost saved) {
                if (!isAdded() || binding == null) return;
                setSubmittingState(false);
                Toast.makeText(requireContext(),
                        isEditMode ? "Đã cập nhật tin tìm bạn ở ghép!" : "Đã đăng tin tìm bạn ở ghép thành công!",
                        Toast.LENGTH_SHORT).show();
                Navigation.findNavController(v).navigateUp();
            }

            @Override
            public void onError(@NonNull String message) {
                if (!isAdded() || binding == null) return;
                setSubmittingState(false);
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
            }
        };

        if (isEditMode && editingPost != null) {
            viewModel.updatePost(token, post, callback);
        } else {
            viewModel.createPost(token, post, callback);
        }
    }

    private void setSubmittingState(boolean loading) {
        isSubmitting = loading;
        if (binding == null) return;
        binding.btnSubmitRoommatePost.setEnabled(!loading);
        binding.btnSubmitRoommatePost.setText(loading ? "" : (isEditMode ? "Cập nhật tin" : "Đăng tin ngay"));
        binding.progressRoommateSubmit.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    @Nullable
    private String getSelectedGender() {
        int checkedId = binding.chipGroupGender.getCheckedChipId();
        if (checkedId == R.id.chip_gender_male) return "MALE";
        if (checkedId == R.id.chip_gender_female) return "FEMALE";
        if (checkedId == R.id.chip_gender_any) return "ANY";
        return null;
    }

    private String formatDisplayDate(String isoDate) {
        String[] p = isoDate.split("-");
        if (p.length == 3) return p[2] + "/" + p[1] + "/" + p[0];
        return isoDate;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
