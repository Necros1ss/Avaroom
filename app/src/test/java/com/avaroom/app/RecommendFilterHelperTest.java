package com.avaroom.app;

import static org.junit.Assert.assertEquals;

import com.avaroom.app.data.model.response.RoomResponse;
import com.avaroom.app.ui.student.StudentHomeFragment;
import com.google.gson.Gson;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class RecommendFilterHelperTest {

    private final Gson gson = new Gson();

    @Test
    public void filtersByMinAreaAndRoomCategory() {
        RoomResponse landlordSmall = gson.fromJson("{\"id\":1,\"area\":16,\"room_type\":\"PRIVATE_ROOM\"}", RoomResponse.class);
        RoomResponse landlordLarge = gson.fromJson("{\"id\":2,\"area\":25,\"room_type\":\"MINI_APARTMENT\"}", RoomResponse.class);
        RoomResponse sharedLarge = gson.fromJson("{\"id\":3,\"area\":28,\"room_type\":\"SHARED_ROOM\"}", RoomResponse.class);
        List<RoomResponse> all = Arrays.asList(landlordSmall, landlordLarge, sharedLarge);

        // No filter
        assertEquals(3, StudentHomeFragment.filterRecommendedRooms(all, 0f, null).size());
        // Min area 20m2
        assertEquals(2, StudentHomeFragment.filterRecommendedRooms(all, 20f, null).size());
        // Landlord only + min area 20m2
        List<RoomResponse> landlord20 = StudentHomeFragment.filterRecommendedRooms(all, 20f, "LANDLORD");
        assertEquals(1, landlord20.size());
        assertEquals(2L, landlord20.get(0).getId());
        // Shared room only
        List<RoomResponse> shared = StudentHomeFragment.filterRecommendedRooms(all, 0f, "SHARED_ROOM");
        assertEquals(1, shared.size());
        assertEquals(3L, shared.get(0).getId());
    }
}
