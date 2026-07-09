package com.lol.beapi.lolbeapi.modules.room.event;

import java.time.Instant;

public record RoomPlayerSummary(
        String playerId,
        String participantStatus,
        Instant joinedAt
) {
}
