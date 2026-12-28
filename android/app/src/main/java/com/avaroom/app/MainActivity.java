package com.avaroom.app;

import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.fragment.NavHostFragment;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.ApiService;
import com.avaroom.app.data.remote.RetrofitClient;
import com.avaroom.app.ui.landlord.LandlordMainActivity;
import com.avaroom.app.ui.student.StudentMainActivity;
import com.avaroom.app.utils.TokenManager;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity {

    private static final long SESSION_CHECK_TIMEOUT_MS = 3_000L;

    private Call<ApiResponse<Map<String, Object>>> sessionCheckCall;
    private boolean onboardingShown;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        RetrofitClient.init(this);
        if (savedInstanceState == null
                && TokenManager.isLoggedIn(this)
                && !TokenManager.isRequiresEkyc(this)
                && hasNetwork(this)) {
            String token = TokenManager.getToken(this);
            if (token != null) {
                sessionCheckCall = verifySession(
                        RetrofitClient.getApiService(),
                        token,
                        SESSION_CHECK_TIMEOUT_MS,
                        this::openHome,
                        this::showOnboarding
                );
                return;
            }
        }
        showOnboarding();
    }

    @Override
    protected void onDestroy() {
        if (sessionCheckCall != null) {
            sessionCheckCall.cancel();
            sessionCheckCall = null;
        }
        super.onDestroy();
    }

    private void openHome() {
        if (isFinishing() || isDestroyed()) return;
        Class<?> target = "LANDLORD".equalsIgnoreCase(TokenManager.getUserRole(this))
                ? LandlordMainActivity.class
                : StudentMainActivity.class;
        startActivity(new Intent(this, target));
        finish();
    }

    private void showOnboarding() {
        if (onboardingShown || isFinishing() || isDestroyed()) return;
        onboardingShown = true;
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
            ViewCompat.requestApplyInsets(navHostView);
        }

        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment_auth);
        if (navHostFragment != null) {
            androidx.navigation.NavController navController = navHostFragment.getNavController();
            if (TokenManager.hasSeenOnboarding(this)) {
                androidx.navigation.NavGraph graph = navController.getNavInflater().inflate(R.navigation.nav_graph_auth);
                graph.setStartDestination(R.id.loginFragment);
                navController.setGraph(graph);
            }
        }
    }

    private static boolean hasNetwork(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        Network network = cm.getActiveNetwork();
        if (network == null) return false;
        NetworkCapabilities caps = cm.getNetworkCapabilities(network);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    static Call<ApiResponse<Map<String, Object>>> verifySession(
            ApiService api,
            String token,
            long timeoutMs,
            Runnable onAuthenticated,
            Runnable onFallback
    ) {
        Call<ApiResponse<Map<String, Object>>> call = api.getMe(token);
        // Cap startup check so an unreachable server falls back to onboarding quickly
        call.timeout().timeout(timeoutMs, TimeUnit.MILLISECONDS);
        call.enqueue(new Callback<ApiResponse<Map<String, Object>>>() {
            @Override
            public void onResponse(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                   @NonNull Response<ApiResponse<Map<String, Object>>> response) {
                if (response.isSuccessful()
                        && response.body() != null
                        && response.body().isSuccess()
                        && response.body().getData() != null) {
                    onAuthenticated.run();
                } else {
                    onFallback.run();
                }
            }

            @Override
            public void onFailure(@NonNull Call<ApiResponse<Map<String, Object>>> call,
                                  @NonNull Throwable t) {
                // OkHttp marks the call as canceled on timeout too, so always invoke fallback
                // and let Activity lifecycle guards ignore callbacks after destroy.
                onFallback.run();
            }
        });
        return call;
    }
}
