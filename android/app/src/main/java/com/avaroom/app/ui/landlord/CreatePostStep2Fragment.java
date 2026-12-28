package com.avaroom.app.ui.landlord;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.avaroom.app.R;
import java.util.ArrayList;
import java.util.List;

public class CreatePostStep2Fragment extends Fragment {
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_create_post_step2, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        CheckBox cbAc = view.findViewById(R.id.cb_amenity_ac);
        CheckBox cbFridge = view.findViewById(R.id.cb_amenity_fridge);
        CheckBox cbWasher = view.findViewById(R.id.cb_amenity_washer);
        CheckBox cbSecurity = view.findViewById(R.id.cb_amenity_security);
        CheckBox cbWifi = view.findViewById(R.id.cb_amenity_wifi);
        CheckBox cbPrivateBath = view.findViewById(R.id.cb_amenity_private_bath);
        CheckBox cbKitchen = view.findViewById(R.id.cb_amenity_kitchen);
        CheckBox cbParking = view.findViewById(R.id.cb_amenity_parking);
        TextView tvCount = view.findViewById(R.id.tv_amenity_count);

        CheckBox[] boxes = {cbAc, cbFridge, cbWasher, cbSecurity, cbWifi, cbPrivateBath, cbKitchen, cbParking};
        Runnable updateCount = () -> {
            int count = 0;
            for (CheckBox cb : boxes) {
                if (cb != null && cb.isChecked()) count++;
            }
            if (tvCount != null) tvCount.setText(count + " đã chọn");
        };
        for (CheckBox cb : boxes) {
            if (cb != null) cb.setOnCheckedChangeListener((btn, checked) -> updateCount.run());
        }
        updateCount.run();

        View btnNext = view.findViewById(R.id.btn_next_step2);
        if (btnNext != null) {
            btnNext.setOnClickListener(v -> {
                Bundle args = getArguments() != null ? new Bundle(getArguments()) : new Bundle();
                boolean hasAc = cbAc != null && cbAc.isChecked();
                boolean hasFridge = cbFridge != null && cbFridge.isChecked();
                boolean hasWasher = cbWasher != null && cbWasher.isChecked();
                boolean hasSecurity = cbSecurity != null && cbSecurity.isChecked();
                boolean hasWifi = cbWifi != null && cbWifi.isChecked();
                boolean hasPrivateBath = cbPrivateBath != null && cbPrivateBath.isChecked();
                boolean hasKitchen = cbKitchen != null && cbKitchen.isChecked();
                boolean hasParking = cbParking != null && cbParking.isChecked();

                args.putBoolean("has_wifi", hasWifi);
                args.putBoolean("has_ac", hasAc);
                args.putBoolean("has_parking", hasParking);
                args.putBoolean("has_private_bathroom", hasPrivateBath);
                args.putBoolean("has_kitchen", hasKitchen);
                args.putBoolean("has_security", hasSecurity);

                List<String> notes = new ArrayList<>();
                if (hasWifi) notes.add("WiFi");
                if (hasAc) notes.add("Điều hòa");
                if (hasPrivateBath) notes.add("WC riêng");
                if (hasKitchen) notes.add("Khu bếp");
                if (hasParking) notes.add("Chỗ để xe");
                if (hasFridge) notes.add("Tủ lạnh 2 cánh");
                if (hasWasher) notes.add("Máy giặt");
                if (hasSecurity) notes.add("An ninh 24/7");
                args.putString("description", notes.isEmpty() ? "" : "Tiện nghi: " + String.join(", ", notes));

                Navigation.findNavController(v).navigate(R.id.action_step2_to_step3, args);
            });
        }

        View btnBack = view.findViewById(R.id.btn_back_step2);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        }
    }
}
