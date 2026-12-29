package com.avaroom.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.annotation.Nullable;

import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.remote.ApiService;
import com.avaroom.app.data.remote.RetrofitClient;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.SocketPolicy;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class RetrofitTokenRefreshTest {

    private MockWebServer server;

    private static class InMemoryTokenStore implements RetrofitClient.TokenStore {
        String accessToken;
        String refreshToken;
        int clearCount = 0;

        InMemoryTokenStore(String accessToken, String refreshToken) {
            this.accessToken = accessToken;
            this.refreshToken = refreshToken;
        }

        @Override public @Nullable String getAccessToken() { return accessToken; }
        @Override public @Nullable String getRefreshToken() { return refreshToken; }
        @Override public void saveTokens(String newAccess, @Nullable String newRefresh) {
            this.accessToken = newAccess;
            if (newRefresh != null && !newRefresh.isEmpty()) {
                this.refreshToken = newRefresh;
            }
        }
        @Override public void clearSession() {
            this.accessToken = null;
            this.refreshToken = null;
            clearCount++;
        }
    }

    @Before
    public void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
    }

    @After
    public void tearDown() throws Exception {
        server.shutdown();
    }

    private ApiService createAuthedApi(InMemoryTokenStore store, AtomicInteger forceLogoutCount) {
        String baseUrl = server.url("/").toString();
        ApiService refreshApi = new Retrofit.Builder()
                .baseUrl(baseUrl)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ApiService.class);

        OkHttpClient client = new OkHttpClient.Builder()
                .authenticator(RetrofitClient.createAuthenticator(
                        baseUrl, store, refreshApi, forceLogoutCount::incrementAndGet))
                .build();

        return new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ApiService.class);
    }

    @Test
    public void on401_rotatesBothAccessAndRefreshTokens_andRetriesRequest() throws Exception {
        InMemoryTokenStore store = new InMemoryTokenStore("old-access", "old-refresh");
        AtomicInteger logoutCount = new AtomicInteger(0);
        ApiService api = createAuthedApi(store, logoutCount);

        // 1. Original /api/auth/me returns 401
        server.enqueue(new MockResponse().setResponseCode(401).setBody("{\"success\":false}"));
        // 2. /api/auth/refresh-token returns rotated tokens
        server.enqueue(new MockResponse().setResponseCode(200).setBody(
                "{\"success\":true,\"data\":{\"access_token\":\"new-access\",\"refresh_token\":\"new-refresh\"}}"));
        // 3. Retried /api/auth/me succeeds
        server.enqueue(new MockResponse().setResponseCode(200).setBody(
                "{\"success\":true,\"data\":{\"id\":1,\"email\":\"sv@test.vn\"}}"));

        Response<ApiResponse<Map<String, Object>>> res = api.getMe("Bearer old-access").execute();

        assertTrue(res.isSuccessful());
        assertEquals("new-access", store.accessToken);
        assertEquals("new-refresh", store.refreshToken);
        assertEquals(0, logoutCount.get());
        assertEquals("Bearer old-access", server.takeRequest().getHeader("Authorization"));
        assertEquals("/api/auth/refresh-token", server.takeRequest().getPath());
        assertEquals("Bearer new-access", server.takeRequest().getHeader("Authorization"));
    }

    @Test
    public void on401_whenRefreshFailsWithNetworkDisconnect_doesNotLogout() throws Exception {
        InMemoryTokenStore store = new InMemoryTokenStore("old-access", "old-refresh");
        AtomicInteger logoutCount = new AtomicInteger(0);
        ApiService api = createAuthedApi(store, logoutCount);

        server.enqueue(new MockResponse().setResponseCode(401).setBody("{\"success\":false}"));
        server.enqueue(new MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START));

        Response<ApiResponse<Map<String, Object>>> res = api.getMe("Bearer old-access").execute();

        assertFalse(res.isSuccessful());
        assertEquals(401, res.code());
        assertEquals("old-access", store.accessToken);
        assertEquals("old-refresh", store.refreshToken);
        assertEquals(0, logoutCount.get());
        assertEquals(0, store.clearCount);
    }

    @Test
    public void on401_whenRefreshReturns401_clearsSessionAndLogsOutOnce() throws Exception {
        InMemoryTokenStore store = new InMemoryTokenStore("old-access", "old-refresh");
        AtomicInteger logoutCount = new AtomicInteger(0);
        ApiService api = createAuthedApi(store, logoutCount);

        server.enqueue(new MockResponse().setResponseCode(401).setBody("{\"success\":false}"));
        server.enqueue(new MockResponse().setResponseCode(401).setBody("{\"success\":false}"));

        Response<ApiResponse<Map<String, Object>>> res = api.getMe("Bearer old-access").execute();

        assertEquals(401, res.code());
        assertEquals(null, store.accessToken);
        assertEquals(null, store.refreshToken);
        assertEquals(1, logoutCount.get());
        assertEquals(1, store.clearCount);
    }

    @Test
    public void on401_whenRefreshReturns403PendingEkyc_doesNotClearSession() throws Exception {
        InMemoryTokenStore store = new InMemoryTokenStore("old-access", "old-refresh");
        AtomicInteger logoutCount = new AtomicInteger(0);
        ApiService api = createAuthedApi(store, logoutCount);

        server.enqueue(new MockResponse().setResponseCode(401).setBody("{\"success\":false}"));
        server.enqueue(new MockResponse().setResponseCode(403).setBody(
                "{\"success\":false,\"code\":\"EKYC_PENDING\",\"message\":\"Tài khoản đang chờ duyệt eKYC\"}"));

        Response<ApiResponse<Map<String, Object>>> res = api.getMe("Bearer old-access").execute();

        assertEquals(401, res.code());
        assertEquals("old-access", store.accessToken);
        assertEquals("old-refresh", store.refreshToken);
        assertEquals(0, logoutCount.get());
        assertEquals(0, store.clearCount);
    }

    @Test
    public void on401_whenRefreshReturns403AccountLocked_clearsSessionAndLogsOut() throws Exception {
        InMemoryTokenStore store = new InMemoryTokenStore("old-access", "old-refresh");
        AtomicInteger logoutCount = new AtomicInteger(0);
        ApiService api = createAuthedApi(store, logoutCount);

        server.enqueue(new MockResponse().setResponseCode(401).setBody("{\"success\":false}"));
        server.enqueue(new MockResponse().setResponseCode(403).setBody(
                "{\"success\":false,\"code\":\"ACCOUNT_LOCKED\",\"message\":\"Tài khoản đã bị khóa\"}"));

        Response<ApiResponse<Map<String, Object>>> res = api.getMe("Bearer old-access").execute();

        assertEquals(401, res.code());
        assertEquals(null, store.accessToken);
        assertEquals(null, store.refreshToken);
        assertEquals(1, logoutCount.get());
        assertEquals(1, store.clearCount);
    }
}
