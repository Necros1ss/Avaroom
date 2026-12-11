package com.avaroom.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.avaroom.app.ui.student.BookingFragment;
import com.avaroom.app.utils.RoomActionHelper;

import org.junit.Test;

import java.util.Calendar;
import java.util.TimeZone;

import okhttp3.MediaType;
import okhttp3.ResponseBody;
import retrofit2.Response;

public class QaFixesUnitTest {

    private static final TimeZone VN_TZ = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");

    private Calendar vnCal(int year, int monthZeroBased, int day, int hour, int minute) {
        Calendar cal = Calendar.getInstance(VN_TZ);
        cal.set(year, monthZeroBased, day, hour, minute, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal;
    }

    @Test
    public void isSlotInPast_checksDatesAndTodayHoursInVietnamTimezone() {
        Calendar nowVn = vnCal(2026, Calendar.DECEMBER, 11, 14, 15);
        Calendar yesterday = vnCal(2026, Calendar.DECEMBER, 10, 0, 0);
        Calendar today = vnCal(2026, Calendar.DECEMBER, 11, 0, 0);
        Calendar tomorrow = vnCal(2026, Calendar.DECEMBER, 12, 0, 0);

        assertTrue(BookingFragment.isSlotInPast(yesterday, "19:30", nowVn));
        assertFalse(BookingFragment.isSlotInPast(tomorrow, "09:00", nowVn));

        assertTrue(BookingFragment.isSlotInPast(today, "09:00", nowVn));
        assertTrue(BookingFragment.isSlotInPast(today, "14:00", nowVn));
        assertTrue(BookingFragment.isSlotInPast(today, "14:15", nowVn));
        assertFalse(BookingFragment.isSlotInPast(today, "15:30", nowVn));
        assertFalse(BookingFragment.isSlotInPast(today, "19:30", nowVn));
    }

    @Test
    public void formatters_mapEnumsToVietnameseAndStripSeconds() {
        assertEquals("Còn phòng", RoomActionHelper.formatRoomStatus("AVAILABLE"));
        assertEquals("Đã cho thuê", RoomActionHelper.formatRoomStatus("RENTED"));
        assertEquals("Đang ẩn", RoomActionHelper.formatRoomStatus("HIDDEN"));

        assertEquals("Phòng trọ riêng", RoomActionHelper.formatRoomType("PRIVATE_ROOM"));
        assertEquals("Chung cư mini", RoomActionHelper.formatRoomType("MINI_APARTMENT"));
        assertEquals("Ở ghép", RoomActionHelper.formatRoomType("SHARED_ROOM"));
        assertEquals("Ký túc xá", RoomActionHelper.formatRoomType("DORMITORY"));
        assertEquals("Nhà nguyên căn", RoomActionHelper.formatRoomType("WHOLE_HOUSE"));

        assertEquals("Chờ xác nhận", RoomActionHelper.formatAppointmentStatus("PENDING"));
        assertEquals("Đã xác nhận", RoomActionHelper.formatAppointmentStatus("CONFIRMED"));
        assertEquals("Đã hoàn thành", RoomActionHelper.formatAppointmentStatus("COMPLETED"));
        assertEquals("Đã hủy", RoomActionHelper.formatAppointmentStatus("CANCELLED"));
        assertEquals("Từ chối", RoomActionHelper.formatAppointmentStatus("REJECTED"));

        assertEquals("16:30", RoomActionHelper.formatShortTime("16:30:00"));
        assertEquals("09:00", RoomActionHelper.formatShortTime("09:00"));
    }

    @Test
    public void extractErrorMessage_parsesJsonMessageAndFallsBackCleanly() {
        ResponseBody body = ResponseBody.create(
                "{\"success\":false,\"message\":\"Bạn chỉ có thể đánh giá sau khi đã xem phòng\"}",
                MediaType.parse("application/json"));
        Response<Object> err = Response.error(403, body);
        assertEquals("Bạn chỉ có thể đánh giá sau khi đã xem phòng",
                RoomActionHelper.extractErrorMessage(err, "Fallback"));

        ResponseBody invalidBody = ResponseBody.create("not-json", MediaType.parse("text/plain"));
        assertEquals("Fallback",
                RoomActionHelper.extractErrorMessage(Response.error(500, invalidBody), "Fallback"));
    }
}
