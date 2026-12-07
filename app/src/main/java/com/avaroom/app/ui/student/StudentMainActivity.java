package com.avaroom.app.ui.student;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;
import com.avaroom.app.R;
import com.avaroom.app.data.remote.RetrofitClient;

public class StudentMainActivity extends AppCompatActivity {

    private NavController navController;
    private View bottomNavLayout;
    private TextView tvNavHome, tvNavMap, tvNavChat, tvNavAccount, tvNavChatBadge;
    private final com.avaroom.app.data.remote.ChatSocketManager.Listener badgeSocketListener =
            com.avaroom.app.data.remote.ChatSocketManager.createRefreshListener(() ->
                    com.avaroom.app.utils.RoomActionHelper.refreshUnreadChatBadge(this, tvNavChatBadge));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        if (!com.avaroom.app.utils.TokenManager.requireRole(this, "STUDENT")) return;
        RetrofitClient.init(this);
        com.avaroom.app.utils.FcmTokenHelper.syncToken(this);
        setContentView(R.layout.activity_student_main);

        View rootView = findViewById(android.R.id.content);
        if (rootView != null) {
            ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, windowInsets) -> {
                Insets insets = windowInsets.getInsets(
                        WindowInsetsCompat.Type.systemBars()
                                | WindowInsetsCompat.Type.displayCutout()
                                | WindowInsetsCompat.Type.ime()
                );
                v.setPadding(insets.left, insets.top, insets.right, insets.bottom);
                return WindowInsetsCompat.CONSUMED;
            });
        }

        bottomNavLayout = findViewById(R.id.include_bottom_nav_student);
        tvNavHome = findViewById(R.id.tv_nav_home);
        tvNavMap = findViewById(R.id.tv_nav_map);
        tvNavChat = findViewById(R.id.tv_nav_chat);
        tvNavAccount = findViewById(R.id.tv_nav_account);
        tvNavChatBadge = findViewById(R.id.tv_nav_chat_badge);

        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment_student);
        if (navHostFragment != null) {
            navController = navHostFragment.getNavController();
            setupBottomNavigation();
        }
    }

    private void setupBottomNavigation() {
        NavOptions navOptions = new NavOptions.Builder()
                .setLaunchSingleTop(true)
                .setPopUpTo(R.id.studentHomeFragment, false)
                .build();

        findViewById(R.id.nav_item_home).setOnClickListener(v -> {
            if (navController.getCurrentDestination() != null &&
                    navController.getCurrentDestination().getId() != R.id.studentHomeFragment) {
                navController.navigate(R.id.studentHomeFragment, null, navOptions);
            }
        });

        findViewById(R.id.nav_item_map).setOnClickListener(v -> {
            if (navController.getCurrentDestination() != null &&
                    navController.getCurrentDestination().getId() != R.id.mapFragment) {
                navController.navigate(R.id.mapFragment, null, navOptions);
            }
        });

        findViewById(R.id.nav_item_chat).setOnClickListener(v -> {
            if (navController.getCurrentDestination() != null &&
                    navController.getCurrentDestination().getId() != R.id.chatListFragment) {
                navController.navigate(R.id.chatListFragment, null, navOptions);
            }
        });

        findViewById(R.id.nav_item_account).setOnClickListener(v -> {
            if (navController.getCurrentDestination() != null &&
                    navController.getCurrentDestination().getId() != R.id.studentAccountFragment) {
                navController.navigate(R.id.studentAccountFragment, null, navOptions);
            }
        });

        navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
            int id = destination.getId();
            if (id == R.id.studentHomeFragment || id == R.id.mapFragment ||
                    id == R.id.chatListFragment || id == R.id.studentAccountFragment) {
                bottomNavLayout.setVisibility(View.VISIBLE);
                updateActiveTab(id);
                com.avaroom.app.utils.RoomActionHelper.refreshUnreadChatBadge(this, tvNavChatBadge);
            } else {
                bottomNavLayout.setVisibility(View.GONE);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        com.avaroom.app.data.remote.ChatSocketManager.getInstance().ensureConnected(this);
        com.avaroom.app.data.remote.ChatSocketManager.getInstance().addListener(badgeSocketListener);
        com.avaroom.app.utils.RoomActionHelper.refreshUnreadChatBadge(this, tvNavChatBadge);
    }

    @Override
    protected void onPause() {
        super.onPause();
        com.avaroom.app.data.remote.ChatSocketManager.getInstance().removeListener(badgeSocketListener);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!isChangingConfigurations()) {
            com.avaroom.app.data.remote.ChatSocketManager.getInstance().disconnect();
        }
    }

    private void updateActiveTab(int activeDestinationId) {
        int colorActive = ContextCompat.getColor(this, R.color.primary_dark);
        int colorInactive = ContextCompat.getColor(this, R.color.text_secondary);

        tvNavHome.setTextColor(activeDestinationId == R.id.studentHomeFragment ? colorActive : colorInactive);
        tvNavHome.setTypeface(null, activeDestinationId == R.id.studentHomeFragment ? Typeface.BOLD : Typeface.NORMAL);

        tvNavMap.setTextColor(activeDestinationId == R.id.mapFragment ? colorActive : colorInactive);
        tvNavMap.setTypeface(null, activeDestinationId == R.id.mapFragment ? Typeface.BOLD : Typeface.NORMAL);

        tvNavChat.setTextColor(activeDestinationId == R.id.chatListFragment ? colorActive : colorInactive);
        tvNavChat.setTypeface(null, activeDestinationId == R.id.chatListFragment ? Typeface.BOLD : Typeface.NORMAL);

        tvNavAccount.setTextColor(activeDestinationId == R.id.studentAccountFragment ? colorActive : colorInactive);
        tvNavAccount.setTypeface(null, activeDestinationId == R.id.studentAccountFragment ? Typeface.BOLD : Typeface.NORMAL);
    }
}