package com.avaroom.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.fragment.NavHostFragment;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.ui.landlord.LandlordMainActivity;
import com.avaroom.app.ui.student.StudentMainActivity;
import com.avaroom.app.utils.TokenManager;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        RetrofitClient.init(this);
        if (TokenManager.isLoggedIn(this) && !TokenManager.isRequiresEkyc(this)) {
            Class<?> target = "LANDLORD".equalsIgnoreCase(TokenManager.getUserRole(this))
                    ? LandlordMainActivity.class
                    : StudentMainActivity.class;
            startActivity(new Intent(this, target));
            finish();
            return;
        }
        setContentView(R.layout.activity_main);

        View navHostView = findViewById(R.id.nav_host_fragment_auth);
        if (navHostView != null) {
            ViewCompat.setOnApplyWindowInsetsListener(navHostView, (v, windowInsets) -> {
                Insets insets = windowInsets.getInsets(
                        WindowInsetsCompat.Type.systemBars()
                                | WindowInsetsCompat.Type.displayCutout()
                                | WindowInsetsCompat.Type.ime()
                );
                v.setPadding(insets.left, insets.top, insets.right, insets.bottom);
                return WindowInsetsCompat.CONSUMED;
            });
        }

        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment_auth);
        if (navHostFragment != null) {
            navHostFragment.getNavController();
        }
    }
}
