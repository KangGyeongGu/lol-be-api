package com.lol.beapi.lolbeapi.state.room.dto;

import java.time.Instant;
import java.util.UUID;

public record RoomKickRecord(
        UUID roomId,
        UUID userId,
        UUID kickedByUserId,
        Instant kickedAt
) {
}
