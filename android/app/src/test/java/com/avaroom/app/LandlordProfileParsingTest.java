package com.avaroom.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.avaroom.app.data.model.response.LandlordProfileResponse;
import com.google.gson.Gson;

import org.junit.Test;

public class LandlordProfileParsingTest {

    private final Gson gson = new Gson();

    @Test
    public void parsesFullCccdDetailsFromLandlordProfile() {
        String json = "{"
                + "\"id\":12,"
                + "\"email\":\"chutro@gmail.com\","
                + "\"full_name\":\"Nguyễn Văn A\","
                + "\"phone_number\":\"0987654321\","
                + "\"landlordProfile\":{"
                + "  \"contact_address\":\"123 Lý Thường Kiệt\","
                + "  \"identity_card_number\":\"001202001234\","
                + "  \"cccd_full_name\":\"NGUYỄN VĂN A\","
                + "  \"date_of_birth\":\"15/08/1990\","
                + "  \"gender\":\"Nam\","
                + "  \"place_of_origin\":\"Nam Định\","
                + "  \"place_of_residence\":\"Quận 1, TP.HCM\","
                + "  \"issue_date\":\"10/05/2021\","
                + "  \"issue_place\":\"Cục Cảnh sát QLHC về TTXH\""
                + "}"
                + "}";

        LandlordProfileResponse res = gson.fromJson(json, LandlordProfileResponse.class);

        assertEquals(12L, res.getId());
        assertEquals("chutro@gmail.com", res.getEmail());
        assertEquals("Nguyễn Văn A", res.getFullName());
        assertEquals("0987654321", res.getPhoneNumber());
        assertEquals("123 Lý Thường Kiệt", res.getContactAddress());
        assertTrue(res.hasCccdInfo());
        assertEquals("001202001234", res.getIdentityCardNumber());
        assertEquals("NGUYỄN VĂN A", res.getCccdFullName());
        assertEquals("15/08/1990", res.getDateOfBirth());
        assertEquals("Nam", res.getGender());
        assertEquals("Nam Định", res.getPlaceOfOrigin());
        assertEquals("Quận 1, TP.HCM", res.getPlaceOfResidence());
        assertEquals("10/05/2021", res.getIssueDate());
        assertEquals("Cục Cảnh sát QLHC về TTXH", res.getIssuePlace());
    }

    @Test
    public void handlesNullLandlordProfileWithoutErrors() {
        String json = "{"
                + "\"id\":12,"
                + "\"email\":\"chutro@gmail.com\","
                + "\"full_name\":\"Chủ Trọ Demo\","
                + "\"phone_number\":\"0987654321\","
                + "\"landlordProfile\":null"
                + "}";

        LandlordProfileResponse res = gson.fromJson(json, LandlordProfileResponse.class);

        assertEquals("chutro@gmail.com", res.getEmail());
        assertEquals("Chủ Trọ Demo", res.getFullName());
        assertEquals("0987654321", res.getPhoneNumber());
        assertNull(res.getContactAddress());
        assertFalse(res.hasCccdInfo());
        assertNull(res.getIdentityCardNumber());
    }
}
