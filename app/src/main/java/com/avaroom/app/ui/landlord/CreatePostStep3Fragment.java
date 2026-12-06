package com.avaroom.app.ui.landlord;

import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.avaroom.app.R;
import java.util.ArrayList;

public class CreatePostStep3Fragment extends Fragment {
    private final ArrayList<String> selectedImageUris = new ArrayList<>();

    private final ActivityResultLauncher<String> pickImagesLauncher =
            registerForActivityResult(new ActivityResultContracts.GetMultipleContents(), uris -> {
                if (uris == null || uris.isEmpty() || !isAdded()) return;
                selectedImageUris.clear();
                for (Uri uri : uris) {
                    selectedImageUris.add(uri.toString());
                }
                Toast.makeText(requireContext(), "Đã chọn " + selectedImageUris.size() + " ảnh phòng trọ", Toast.LENGTH_SHORT).show();
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_create_post_step3, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        View btnTake = view.findViewById(R.id.btn_take_panorama);
        if (btnTake != null) {
            btnTake.setOnClickListener(v -> pickImagesLauncher.launch("image/*"));
        }
        View btnChoose = view.findViewById(R.id.btn_choose_360_file);
        if (btnChoose != null) {
            btnChoose.setOnClickListener(v -> pickImagesLauncher.launch("image/*"));
        }

        View btnNext = view.findViewById(R.id.btn_next_step3);
        if (btnNext != null) {
            btnNext.setOnClickListener(v -> {
                Bundle args = getArguments() != null ? new Bundle(getArguments()) : new Bundle();
                if (!selectedImageUris.isEmpty()) {
                    args.putStringArrayList("image_uris", selectedImageUris);
                }
                Navigation.findNavController(v).navigate(R.id.action_step3_to_step4, args);
            });
        }

        View btnBack = view.findViewById(R.id.btn_back_step3);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        }
    }
}
