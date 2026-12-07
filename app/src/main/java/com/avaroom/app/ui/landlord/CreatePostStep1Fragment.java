package com.avaroom.app.ui.landlord;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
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
import com.mapbox.geojson.Point;
import com.mapbox.maps.CameraOptions;
import com.mapbox.maps.Style;
import com.mapbox.maps.plugin.Plugin;
import com.mapbox.maps.plugin.annotation.AnnotationConfig;
import com.mapbox.maps.plugin.annotation.AnnotationPlugin;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationManager;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationManagerKt;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationOptions;
import com.mapbox.maps.plugin.gestures.GesturesUtils;

import java.util.Locale;

public class CreatePostStep1Fragment extends Fragment {

    private FragmentCreatePostStep1Binding binding;
    private String selectedRoomType = "MINI_APARTMENT";
    private double pinnedLat = 21.0048;
    private double pinnedLng = 105.8453;
    private PointAnnotationManager pinAnnotationManager;
    private Bitmap pinBitmap;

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

        binding.chipTypeMini.setOnClickListener(v -> selectRoomType(binding.chipTypeMini, "MINI_APARTMENT"));
        binding.chipTypePrivate.setOnClickListener(v -> selectRoomType(binding.chipTypePrivate, "PRIVATE_ROOM"));
        binding.chipTypeShared.setOnClickListener(v -> selectRoomType(binding.chipTypeShared, "SHARED_ROOM"));
        binding.chipTypeDorm.setOnClickListener(v -> selectRoomType(binding.chipTypeDorm, "DORMITORY"));
        binding.chipTypeHouse.setOnClickListener(v -> selectRoomType(binding.chipTypeHouse, "WHOLE_HOUSE"));

        binding.btnNextStep2.setOnClickListener(v -> {
            Bundle args = buildStep1Bundle();
            if (args != null) {
                Navigation.findNavController(v).navigate(R.id.action_step1_to_step2, args);
            }
        });

        setupMiniMap();
        setupAddressGeocode();
    }

    private void setupAddressGeocode() {
        binding.etPostAddress.setOnEditorActionListener((v, actionId, event) -> {
            boolean isEnter = event != null
                    && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER
                    && event.getAction() == android.view.KeyEvent.ACTION_DOWN;
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                    || actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                    || isEnter) {
                String query = binding.etPostAddress.getText() != null
                        ? binding.etPostAddress.getText().toString().trim() : "";
                if (!query.isEmpty()) {
                    geocodeAddress(query);
                }
                return true;
            }
            return false;
        });
    }

    private void geocodeAddress(@NonNull String query) {
        String token = getString(R.string.mapbox_access_token);
        if (token.isEmpty()) return;
        String encoded;
        try {
            encoded = java.net.URLEncoder.encode(query, "UTF-8");
        } catch (Exception e) {
            return;
        }
        String url = "https://api.mapbox.com/geocoding/v5/mapbox.places/" + encoded
                + ".json?country=vn&limit=1&access_token=" + token;
        okhttp3.Request req = new okhttp3.Request.Builder().url(url).build();
        com.avaroom.app.data.remote.RetrofitClient.getHttpClient().newCall(req)
                .enqueue(new okhttp3.Callback() {
                    @Override
                    public void onFailure(@NonNull okhttp3.Call call, @NonNull java.io.IOException e) {
                        if (!isAdded()) return;
                        requireActivity().runOnUiThread(() -> {
                            if (!isAdded() || binding == null) return;
                            Toast.makeText(requireContext(), "Không thể tìm tọa độ địa chỉ", Toast.LENGTH_SHORT).show();
                        });
                    }

                    @Override
                    public void onResponse(@NonNull okhttp3.Call call, @NonNull okhttp3.Response response)
                            throws java.io.IOException {
                        String body = response.body() != null ? response.body().string() : "";
                        if (!isAdded()) return;
                        try {
                            org.json.JSONArray features = new org.json.JSONObject(body).optJSONArray("features");
                            if (features != null && features.length() > 0) {
                                org.json.JSONArray center = features.getJSONObject(0).optJSONArray("center");
                                if (center != null && center.length() >= 2) {
                                    double lng = center.getDouble(0);
                                    double lat = center.getDouble(1);
                                    requireActivity().runOnUiThread(() -> {
                                        if (!isAdded() || binding == null) return;
                                        pinnedLat = lat;
                                        pinnedLng = lng;
                                        if (binding.tvPinCoords != null) {
                                            binding.tvPinCoords.setText(String.format(Locale.US, "%.4f, %.4f", lat, lng));
                                        }
                                        Point p = Point.fromLngLat(lng, lat);
                                        binding.mapPostPin.getMapboxMap().setCamera(
                                                new CameraOptions.Builder().center(p).zoom(15.5).build());
                                        updatePin(p);
                                    });
                                    return;
                                }
                            }
                            requireActivity().runOnUiThread(() -> {
                                if (!isAdded() || binding == null) return;
                                Toast.makeText(requireContext(), "Không tìm thấy vị trí phù hợp trên bản đồ", Toast.LENGTH_SHORT).show();
                            });
                        } catch (Exception ignored) {}
                    }
                });
    }

    private void setupMiniMap() {
        if (binding.mapPostPin == null) return;
        Point initial = Point.fromLngLat(pinnedLng, pinnedLat);
        binding.mapPostPin.getMapboxMap().setCamera(
                new CameraOptions.Builder().center(initial).zoom(14.5).build()
        );
        binding.mapPostPin.getMapboxMap().loadStyle(Style.MAPBOX_STREETS, style -> {
            if (!isAdded() || binding == null) return;
            AnnotationPlugin annotationPlugin = binding.mapPostPin.getPlugin(Plugin.MAPBOX_ANNOTATION_PLUGIN_ID);
            if (annotationPlugin != null) {
                pinAnnotationManager = PointAnnotationManagerKt.createPointAnnotationManager(
                        annotationPlugin, new AnnotationConfig()
                );
                pinBitmap = createPinBitmap();
                updatePin(initial);
            }
        });

        GesturesUtils.addOnMapClickListener(binding.mapPostPin.getMapboxMap(), point -> {
            pinnedLat = point.latitude();
            pinnedLng = point.longitude();
            if (binding != null && binding.tvPinCoords != null) {
                binding.tvPinCoords.setText(String.format(Locale.US, "%.4f, %.4f", pinnedLat, pinnedLng));
            }
            updatePin(point);
            return true;
        });
    }

    private void updatePin(@NonNull Point point) {
        if (pinAnnotationManager == null || pinBitmap == null) return;
        pinAnnotationManager.deleteAll();
        pinAnnotationManager.create(new PointAnnotationOptions()
                .withPoint(point)
                .withIconImage(pinBitmap));
    }

    private Bitmap createPinBitmap() {
        int size = 64;
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.parseColor("#E11D48"));
        canvas.drawCircle(size / 2f, size / 2f, 20f, paint);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(size / 2f, size / 2f, 8f, paint);
        return bmp;
    }

    private void selectRoomType(TextView selected, String roomType) {
        selectedRoomType = roomType;
        TextView[] chips = {
                binding.chipTypeMini,
                binding.chipTypePrivate,
                binding.chipTypeShared,
                binding.chipTypeDorm,
                binding.chipTypeHouse
        };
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

        long price;
        double area;
        try {
            price = Long.parseLong(priceRaw);
            area = areaRaw.isEmpty() ? 20.0 : Double.parseDouble(areaRaw);
        } catch (NumberFormatException e) {
            Toast.makeText(requireContext(), "Giá thuê hoặc diện tích không hợp lệ", Toast.LENGTH_SHORT).show();
            return null;
        }
        if (price <= 0 || area <= 0) {
            Toast.makeText(requireContext(), "Giá thuê và diện tích phải lớn hơn 0", Toast.LENGTH_SHORT).show();
            return null;
        }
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
        args.putDouble("latitude", pinnedLat);
        args.putDouble("longitude", pinnedLng);
        putOptionalLong(args, "deposit", binding.etPostDeposit);
        putOptionalLong(args, "electricity_cost", binding.etPostElectricity);
        putOptionalLong(args, "water_cost", binding.etPostWater);
        putOptionalLong(args, "internet_cost", binding.etPostInternet);
        putOptionalLong(args, "parking_fee", binding.etPostParking);
        return args;
    }

    private void putOptionalLong(Bundle args, String key, @Nullable android.widget.EditText field) {
        if (field == null || field.getText() == null) return;
        String raw = field.getText().toString().replaceAll("[^0-9]", "");
        if (raw.isEmpty()) return;
        try {
            args.putLong(key, Long.parseLong(raw));
        } catch (NumberFormatException ignored) {}
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        pinAnnotationManager = null;
        pinBitmap = null;
        binding = null;
    }
}
