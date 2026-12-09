package com.avaroom.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.avaroom.app.data.model.response.RoomResponse;
import com.avaroom.app.utils.RoomCompareHelper;
import com.google.gson.Gson;

import org.junit.Test;

import java.util.List;

public class RoomCompareHelperTest {

    private final Gson gson = new Gson();

    @Test
    public void computesPricePerSqmFixedMonthlyCostAndDynamicAmenities() {
        RoomResponse a = gson.fromJson(
                "{\"id\":1,\"price\":2500000,\"internet_cost\":100000,\"parking_fee\":50000,\"area\":20,\"status\":\"AVAILABLE\",\"amenities\":[\"WiFi\",\"Máy giặt\"]}",
                RoomResponse.class);
        RoomResponse b = gson.fromJson(
                "{\"id\":2,\"price\":3600000,\"internet_cost\":0,\"parking_fee\":0,\"area\":30,\"status\":\"RENTED\",\"amenities\":[\"WiFi\",\"Điều hòa\",\"Ban công\"]}",
                RoomResponse.class);

        assertEquals(125000L, RoomCompareHelper.pricePerSqm(a));
        assertEquals(120000L, RoomCompareHelper.pricePerSqm(b));
        assertEquals(2650000L, RoomCompareHelper.fixedMonthlyCost(a));
        assertEquals(3600000L, RoomCompareHelper.fixedMonthlyCost(b));
        assertFalse(RoomCompareHelper.isRented(a));
        assertTrue(RoomCompareHelper.isRented(b));

        // Lower price wins -> A (-1); larger area wins -> B (1)
        assertEquals(-1, RoomCompareHelper.compareLowerBetter(a.getPrice(), b.getPrice()));
        assertEquals(1, RoomCompareHelper.compareHigherBetter(a.getArea(), b.getArea()));

        List<String> labels = RoomCompareHelper.mergedAmenityLabels(a, b);
        assertTrue(labels.contains("Máy giặt"));
        assertTrue(labels.contains("Ban công"));
        assertTrue(RoomCompareHelper.hasAmenity(a, "Máy giặt"));
        assertFalse(RoomCompareHelper.hasAmenity(b, "Máy giặt"));
        assertEquals(2, RoomCompareHelper.amenityScore(a, labels));
        assertEquals(3, RoomCompareHelper.amenityScore(b, labels));
    }

    @Test
    public void ratingHighlightRequiresBothSidesToHaveReviews() {
        // Never highlight a 2.0-star room over a 0-review room
        assertEquals(0, RoomCompareHelper.compareRatings(2.0f, 3, null, 0));
        assertEquals(0, RoomCompareHelper.compareRatings(0f, 0, 2.0f, 1));
        // Both have reviews -> higher wins
        assertEquals(1, RoomCompareHelper.compareRatings(4.2f, 5, 4.8f, 10));
        assertEquals(-1, RoomCompareHelper.compareRatings(4.9f, 2, 4.5f, 8));
        assertEquals(0, RoomCompareHelper.compareRatings(4.5f, 2, 4.5f, 8));
    }
}
