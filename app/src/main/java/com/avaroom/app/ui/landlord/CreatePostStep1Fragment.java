package com.avaroom.app.ui.landlord;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.avaroom.app.R;
import com.avaroom.app.databinding.FragmentCreatePostStep1Binding;

public class CreatePostStep1Fragment extends Fragment {

    private FragmentCreatePostStep1Binding binding;
    private String selectedRoomType = "MINI_APARTMENT";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentCreatePostStep1Binding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnBackStep1.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        binding.chipTypeStudio.setOnClickListener(v -> selectRoomType(binding.chipTypeStudio, "MINI_APARTMENT"));
        binding.chipTypeDuplex.setOnClickListener(v -> selectRoomType(binding.chipTypeDuplex, "PRIVATE_ROOM"));
        binding.chipTypeMini.setOnClickListener(v -> selectRoomType(binding.chipTypeMini, "PRIVATE_ROOM"));

        binding.btnSaveDraft.setOnClickListener(v -> {
            Toast.makeText(requireContext(), "Đã lưu nháp tin đăng!", Toast.LENGTH_SHORT).show();
            Navigation.findNavController(v).navigateUp();
        });

        binding.btnNextStep2.setOnClickListener(v -> {
            Bundle args = buildStep1Bundle();
            if (args != null) {
                Navigation.findNavController(v).navigate(R.id.action_step1_to_step2, args);
            }
        });
    }

    private void selectRoomType(TextView selected, String roomType) {
        selectedRoomType = roomType;
        TextView[] chips = {binding.chipTypeStudio, binding.chipTypeDuplex, binding.chipTypeMini};
        for (TextView chip : chips) {
            boolean active = chip == selected;
            chip.setBackgroundResource(active ? R.drawable.bg_button_primary : R.drawable.bg_chip_pill);
            chip.setTextColor(getResources().getColor(active ? R.color.bg_white : R.color.text_primary, null));
        }
    }

    @Nullable
    private Bundle buildStep1Bundle() {
        String title = binding.etPostTitle.getText().toString().trim();
        String fullAddress = binding.etPostAddress.getText().toString().trim();
        String priceRaw = binding.etPostPrice.getText().toString().replaceAll("[^0-9]", "");
        String areaRaw = binding.etPostArea.getText().toString().replaceAll("[^0-9.]", "");

        if (title.isEmpty() || fullAddress.isEmpty() || priceRaw.isEmpty()) {
            Toast.makeText(requireContext(), "Vui lòng nhập tiêu đề, địa chỉ và giá thuê", Toast.LENGTH_SHORT).show();
            return null;
        }

        long price = Long.parseLong(priceRaw);
        double area = areaRaw.isEmpty() ? 20.0 : Double.parseDouble(areaRaw);
        String[] parts = fullAddress.split(",");
        String province = parts.length >= 2 ? parts[parts.length - 1].trim() : "Hà Nội";
        String district = parts.length >= 2 ? parts[parts.length - 2].trim() : "Khác";

        Bundle args = new Bundle();
        args.putString("title", title);
        args.putString("street_address", fullAddress);
        args.putString("district", district);
        args.putString("province", province);
        args.putLong("price", price);
        args.putDouble("area_sqm", area);
        args.putString("room_type", selectedRoomType);
        return args;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
