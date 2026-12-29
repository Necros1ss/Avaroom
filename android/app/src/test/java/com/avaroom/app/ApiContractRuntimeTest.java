package com.avaroom.app;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.avaroom.app.data.model.request.LoginRequest;
import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.AppointmentResponse;
import com.avaroom.app.data.model.response.AuthResponse;
import com.avaroom.app.data.model.response.LandlordProfileResponse;
import com.avaroom.app.data.model.response.RoomResponse;
import com.avaroom.app.data.remote.ApiService;

import org.junit.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class ApiContractRuntimeTest {

    private ApiService createLocalService() {
        return new Retrofit.Builder()
                .baseUrl("http://localhost:3000/")
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ApiService.class);
    }

    @Test
    public void landlordRoomAndAppointmentContracts_workAgainstLocalServer() throws Exception {
        org.junit.Assume.assumeTrue("true".equals(System.getProperty("runLiveIntegrationTests")));
        String testEmail = System.getenv("TEST_LANDLORD_EMAIL");
        String testPassword = System.getenv("TEST_LANDLORD_PASSWORD");
        org.junit.Assume.assumeTrue(testEmail != null && !testEmail.isEmpty() && testPassword != null && !testPassword.isEmpty());

        ApiService api = createLocalService();

        Response<ApiResponse<AuthResponse>> loginRes =
                api.login(new LoginRequest(testEmail, testPassword)).execute();
        assertTrue("Login failed: " + loginRes.code(), loginRes.isSuccessful() && loginRes.body() != null && loginRes.body().isSuccess());
        String token = "Bearer " + loginRes.body().getData().getTokens().getAccessToken();

        Response<ApiResponse<List<RoomResponse>>> myRoomsRes = api.getMyRooms(token).execute();
        assertTrue("getMyRooms failed: " + myRoomsRes.code(), myRoomsRes.isSuccessful() && myRoomsRes.body() != null && myRoomsRes.body().isSuccess());

        Map<String, Object> createBody = new HashMap<>();
        createBody.put("title", "Test Room Contract");
        createBody.put("description", "");
        createBody.put("price", 3500000L);
        createBody.put("area_sqm", 25.0);
        createBody.put("street_address", "125 Xuan Thuy, Cau Giay, Ha Noi");
        createBody.put("district", "Cau Giay");
        createBody.put("province", "Ha Noi");
        createBody.put("room_type", "MINI_APARTMENT");

        Response<ApiResponse<RoomResponse>> createRes = api.createRoom(token, createBody).execute();
        assertTrue("createRoom failed: " + createRes.code(), createRes.isSuccessful() && createRes.body() != null && createRes.body().isSuccess());
        assertNotNull(createRes.body().getData());
        long createdId = createRes.body().getData().getId();
        assertTrue(createdId > 0);

        Response<ApiResponse<Object>> deleteRes = api.deleteRoom(token, createdId).execute();
        assertTrue("deleteRoom failed: " + deleteRes.code(), deleteRes.isSuccessful() && deleteRes.body() != null && deleteRes.body().isSuccess());

        Response<ApiResponse<List<AppointmentResponse>>> apptRes = api.getLandlordAppointments(token, 1, 50).execute();
        assertTrue("getLandlordAppointments failed: " + apptRes.code(), apptRes.isSuccessful() && apptRes.body() != null && apptRes.body().isSuccess());

        Response<ApiResponse<LandlordProfileResponse>> profileRes = api.getLandlordProfile(token).execute();
        assertTrue("getLandlordProfile failed: " + profileRes.code(), profileRes.isSuccessful() && profileRes.body() != null && profileRes.body().isSuccess());
        assertNotNull(profileRes.body().getData());

        Response<ApiResponse<Map<String, Object>>> statsRes = api.getLandlordStats(token, "month").execute();
        assertTrue("getLandlordStats failed: " + statsRes.code(), statsRes.isSuccessful() && statsRes.body() != null && statsRes.body().isSuccess());
        assertNotNull(statsRes.body().getData().get("total_rooms"));

        Response<ApiResponse<Map<String, Object>>> convRes = api.getConversations(token, 1, 10).execute();
        assertTrue("getConversations failed: " + convRes.code(), convRes.isSuccessful() && convRes.body() != null && convRes.body().isSuccess());
        assertNotNull(convRes.body().getData().get("conversations"));
    }
}
