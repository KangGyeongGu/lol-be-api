package com.lol.beapi.lolbeapi.state.room.dto;

import java.time.Instant;
import java.util.UUID;

public record RoomState(
        UUID id,
        String roomName,
        String gameType,
        String language,
        int maxPlayers,
        UUID hostUserId,
        UUID activeGameId,
        Instant createdAt,
        Instant updatedAt
) {
    public static RoomState create(UUID hostUserId, String roomName, String gameType, String language, int maxPlayers) {
        Instant now = Instant.now();
        return new RoomState(
                UUID.randomUUID(),
                roomName,
                gameType,
                language,
                maxPlayers,
                hostUserId,
                null,
                now,
                now
        );
    }

    public boolean isJoinable(long currentPlayers) {
        return activeGameId == null && currentPlayers < maxPlayers;
    }
}
