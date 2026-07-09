package com.lol.beapi.lolbeapi.modules.room.web.response;

import com.lol.beapi.lolbeapi.state.room.dto.RoomState;

import java.time.Instant;
import java.util.UUID;

public record RoomSummaryResponse(
        UUID roomId,
        String roomName,
        String gameType,
        String language,
        int maxPlayers,
        long currentPlayers,
        boolean joinable,
        Instant updatedAt
) {
    public static RoomSummaryResponse from(RoomState room, long currentPlayers) {
        return new RoomSummaryResponse(
                room.id(),
                room.roomName(),
                room.gameType(),
                room.language(),
                room.maxPlayers(),
                currentPlayers,
                room.isJoinable(currentPlayers),
                room.updatedAt()
        );
    }
}
