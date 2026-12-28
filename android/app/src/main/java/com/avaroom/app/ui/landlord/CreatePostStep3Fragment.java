package com.avaroom.app.ui.landlord;

import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.avaroom.app.R;
import com.bumptech.glide.Glide;
import java.util.ArrayList;

public class CreatePostStep3Fragment extends Fragment {
    private final ArrayList<String> selectedImageUris = new ArrayList<>();
    private TextView tvSelectedCount;
    private View hsvSelectedImages;
    private LinearLayout layoutSelectedImages;

    private final ActivityResultLauncher<PickVisualMediaRequest> pickImagesLauncher =
            registerForActivityResult(new ActivityResultContracts.PickMultipleVisualMedia(10), uris -> {
                if (uris == null || uris.isEmpty() || !isAdded()) return;
                selectedImageUris.clear();
                for (Uri uri : uris) {
                    selectedImageUris.add(uri.toString());
                }
                renderSelectedImages();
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

        tvSelectedCount = view.findViewById(R.id.tv_selected_images_count);
        hsvSelectedImages = view.findViewById(R.id.hsv_selected_images);
        layoutSelectedImages = view.findViewById(R.id.layout_selected_images);

        if (selectedImageUris.isEmpty() && getArguments() != null) {
            ArrayList<String> existing = getArguments().getStringArrayList("image_uris");
            if (existing != null) selectedImageUris.addAll(existing);
        }
        renderSelectedImages();

        View.OnClickListener openGallery = v -> pickImagesLauncher.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()
        );

        View btnTake = view.findViewById(R.id.btn_take_panorama);
        if (btnTake != null) {
            btnTake.setOnClickListener(openGallery);
        }
        View btnChoose = view.findViewById(R.id.btn_choose_360_file);
        if (btnChoose != null) {
            btnChoose.setOnClickListener(openGallery);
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

    private void renderSelectedImages() {
        if (!isAdded() || layoutSelectedImages == null || tvSelectedCount == null || hsvSelectedImages == null) return;
        if (selectedImageUris.isEmpty()) {
            tvSelectedCount.setVisibility(View.GONE);
            hsvSelectedImages.setVisibility(View.GONE);
            return;
        }
        tvSelectedCount.setVisibility(View.VISIBLE);
        tvSelectedCount.setText("Đã chọn " + selectedImageUris.size() + " ảnh từ thư viện");
        hsvSelectedImages.setVisibility(View.VISIBLE);
        layoutSelectedImages.removeAllViews();

        int sizePx = Math.round(84 * getResources().getDisplayMetrics().density);
        int marginPx = Math.round(8 * getResources().getDisplayMetrics().density);
        int btnSizePx = Math.round(22 * getResources().getDisplayMetrics().density);
        for (int i = 0; i < selectedImageUris.size(); i++) {
            final int index = i;
            String uriStr = selectedImageUris.get(i);
            android.widget.FrameLayout container = new android.widget.FrameLayout(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sizePx, sizePx);
            lp.setMarginEnd(marginPx);
            container.setLayoutParams(lp);

            ImageView iv = new ImageView(requireContext());
            iv.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundResource(R.drawable.bg_input_field);
            iv.setClipToOutline(true);
            Glide.with(this).load(Uri.parse(uriStr)).centerCrop().into(iv);
            container.addView(iv);

            android.widget.TextView btnRemove = new android.widget.TextView(requireContext());
            android.widget.FrameLayout.LayoutParams rmLp = new android.widget.FrameLayout.LayoutParams(btnSizePx, btnSizePx);
            rmLp.gravity = android.view.Gravity.TOP | android.view.Gravity.END;
            rmLp.topMargin = 4;
            rmLp.rightMargin = 4;
            btnRemove.setLayoutParams(rmLp);
            btnRemove.setText("✕");
            btnRemove.setTextColor(0xFFFFFFFF);
            btnRemove.setTextSize(11f);
            btnRemove.setGravity(android.view.Gravity.CENTER);
            btnRemove.setBackgroundColor(0xB3000000);
            btnRemove.setOnClickListener(v -> {
                if (index >= 0 && index < selectedImageUris.size()) {
                    selectedImageUris.remove(index);
                    renderSelectedImages();
                }
            });
            container.addView(btnRemove);
            layoutSelectedImages.addView(container);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        tvSelectedCount = null;
        hsvSelectedImages = null;
        layoutSelectedImages = null;
    }
}
