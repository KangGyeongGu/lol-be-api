package com.lol.beapi.lolbeapi.modules.room.web.response;

import java.util.List;

public record RoomListResponse(
        List<RoomSummaryResponse> rooms,
        String nextCursor,
        long listVersion
) {
}
