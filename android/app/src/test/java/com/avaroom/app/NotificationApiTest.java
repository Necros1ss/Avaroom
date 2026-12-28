package com.avaroom.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.avaroom.app.data.model.response.ApiResponse;
import com.avaroom.app.data.model.response.DeleteNotificationData;
import com.avaroom.app.data.model.response.NotificationItem;
import com.avaroom.app.data.model.response.NotificationsData;
import com.avaroom.app.data.model.response.ReadAllNotificationsData;
import com.avaroom.app.data.model.response.UnreadCountData;
import com.avaroom.app.data.remote.ApiService;

import org.junit.Before;
import org.junit.Test;

import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.ResponseBody;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class NotificationApiTest {

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private ApiService api;

    @Before
    public void setUp() {
        OkHttpClient client = new OkHttpClient.Builder()
                .addInterceptor(chain -> {
                    Request req = chain.request();
                    HttpUrl url = req.url();
                    String method = req.method();
                    String path = url.encodedPath();
                    String auth = req.header("Authorization");

                    if (auth == null || !auth.startsWith("Bearer ")) {
                        return jsonResponse(req, 401, "{\"success\":false,\"message\":\"Unauthorized\"}");
                    }

                    if ("GET".equals(method) && "/api/notifications".equals(path)) {
                        assertEquals("1", url.queryParameter("page"));
                        assertEquals("20", url.queryParameter("limit"));
                        assertEquals("false", url.queryParameter("is_read"));
                        assertEquals("APPOINTMENT", url.queryParameter("type"));
                        String json = "{"
                                + "\"success\":true,"
                                + "\"message\":\"Lấy danh sách thông báo thành công\","
                                + "\"data\":{"
                                + "  \"notifications\":[{"
                                + "    \"id\":15,\"user_id\":7,\"title\":\"Lịch hẹn mới\","
                                + "    \"content\":\"Khách hẹn xem phòng\","
                                + "    \"type\":\"APPOINTMENT\",\"reference_id\":42,\"reference_type\":\"APPOINTMENT\","
                                + "    \"is_read\":false,\"read_at\":null,\"created_at\":\"2026-12-05T05:00:00.000Z\""
                                + "  }],"
                                + "  \"unread_count\":3,"
                                + "  \"pagination\":{\"page\":1,\"limit\":20,\"total\":1,\"total_pages\":1,\"has_more\":false}"
                                + "}}";
                        return jsonResponse(req, 200, json);
                    } else if ("GET".equals(method) && "/api/notifications/unread-count".equals(path)) {
                        return jsonResponse(req, 200, "{\"success\":true,\"message\":\"OK\",\"data\":{\"unread_count\":3}}");
                    } else if ("PATCH".equals(method) && "/api/notifications/15/read".equals(path)) {
                        String json = "{\"success\":true,\"message\":\"OK\",\"data\":{"
                                + "\"id\":15,\"user_id\":7,\"title\":\"Lịch hẹn mới\",\"content\":\"Khách hẹn xem phòng\","
                                + "\"type\":\"APPOINTMENT\",\"is_read\":true,\"read_at\":\"2026-12-05T05:10:00.000Z\","
                                + "\"created_at\":\"2026-12-05T05:00:00.000Z\"}}";
                        return jsonResponse(req, 200, json);
                    } else if ("PATCH".equals(method) && "/api/notifications/read-all".equals(path)) {
                        return jsonResponse(req, 200, "{\"success\":true,\"message\":\"OK\",\"data\":{\"updated_count\":3}}");
                    } else if ("DELETE".equals(method) && "/api/notifications/15".equals(path)) {
                        return jsonResponse(req, 200, "{\"success\":true,\"message\":\"OK\",\"data\":{\"id\":15}}");
                    }
                    return jsonResponse(req, 404, "{\"success\":false,\"message\":\"Không tìm thấy thông báo\"}");
                })
                .build();

        api = new Retrofit.Builder()
                .baseUrl("http://localhost/")
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ApiService.class);
    }

    @Test
    public void allFiveNotificationEndpoints_parseCorrectly() throws Exception {
        String token = "Bearer test-jwt";

        Response<ApiResponse<NotificationsData>> listRes =
                api.getNotifications(token, 1, 20, Boolean.FALSE, "APPOINTMENT").execute();
        assertTrue(listRes.isSuccessful());
        assertNotNull(listRes.body());
        assertTrue(listRes.body().isSuccess());
        NotificationsData listData = listRes.body().getData();
        assertNotNull(listData);
        assertEquals(3, listData.getUnreadCount());
        assertEquals(1, listData.getNotifications().size());
        NotificationItem item = listData.getNotifications().get(0);
        assertEquals(15L, item.getId());
        assertEquals(7L, item.getUserId());
        assertEquals("APPOINTMENT", item.getType());
        assertEquals(Long.valueOf(42L), item.getReferenceId());
        assertFalse(item.isRead());
        assertNotNull(listData.getPagination());
        assertEquals(1, listData.getPagination().getPage());
        assertEquals(20, listData.getPagination().getLimit());
        assertEquals(1, listData.getPagination().getTotal());
        assertEquals(1, listData.getPagination().getTotalPages());
        assertFalse(listData.getPagination().isHasMore());

        Response<ApiResponse<UnreadCountData>> unreadRes = api.getUnreadNotificationCount(token).execute();
        assertTrue(unreadRes.isSuccessful());
        assertEquals(3, unreadRes.body().getData().getUnreadCount());

        Response<ApiResponse<NotificationItem>> readRes = api.markNotificationAsRead(token, 15L).execute();
        assertTrue(readRes.isSuccessful());
        assertTrue(readRes.body().getData().isRead());
        assertEquals("2026-12-05T05:10:00.000Z", readRes.body().getData().getReadAt());

        Response<ApiResponse<ReadAllNotificationsData>> readAllRes = api.markAllNotificationsAsRead(token).execute();
        assertTrue(readAllRes.isSuccessful());
        assertEquals(3, readAllRes.body().getData().getUpdatedCount());

        Response<ApiResponse<DeleteNotificationData>> delRes = api.deleteNotification(token, 15L).execute();
        assertTrue(delRes.isSuccessful());
        assertEquals(15L, delRes.body().getData().getId());

        Response<ApiResponse<DeleteNotificationData>> notFoundRes = api.deleteNotification(token, 999L).execute();
        assertEquals(404, notFoundRes.code());

        Response<ApiResponse<UnreadCountData>> unauthRes = api.getUnreadNotificationCount("").execute();
        assertEquals(401, unauthRes.code());
    }

    private static okhttp3.Response jsonResponse(Request req, int code, String json) {
        return new okhttp3.Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(code == 200 ? "OK" : "Error")
                .body(ResponseBody.create(json, JSON))
                .build();
    }
}
