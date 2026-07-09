package com.lol.beapi.lolbeapi.modules.room.web.response;

import com.lol.beapi.lolbeapi.state.room.dto.RoomPlayerState;
import com.lol.beapi.lolbeapi.state.room.dto.RoomState;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RoomDetailResponse(
        UUID roomId,
        String roomName,
        String gameType,
        String language,
        int maxPlayers,
        UUID hostPlayerId,
        UUID activeGameId,
        List<PlayerSummary> players,
        Instant createdAt,
        Instant updatedAt
) {
    public record PlayerSummary(UUID playerId, String participantStatus, Instant joinedAt) {
    }

    public static RoomDetailResponse from(RoomState room, List<RoomPlayerState> active) {
        List<PlayerSummary> players = active.stream()
                .map(player -> new PlayerSummary(player.id(), player.participantStatus().name(), player.joinedAt()))
                .toList();

        UUID hostPlayerId = active.stream()
                .filter(player -> player.userId().equals(room.hostUserId()))
                .map(RoomPlayerState::id)
                .findFirst()
                .orElse(null);

        return new RoomDetailResponse(
                room.id(),
                room.roomName(),
                room.gameType(),
                room.language(),
                room.maxPlayers(),
                hostPlayerId,
                room.activeGameId(),
                players,
                room.createdAt(),
                room.updatedAt()
        );
    }
}
