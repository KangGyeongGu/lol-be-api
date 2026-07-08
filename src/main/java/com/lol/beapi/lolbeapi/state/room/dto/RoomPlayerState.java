package com.lol.beapi.lolbeapi.state.room.dto;

import com.lol.beapi.lolbeapi.modules.room.domain.ParticipantStatus;

import java.time.Instant;
import java.util.UUID;

public record RoomPlayerState(
        UUID id,
        UUID roomId,
        UUID userId,
        ParticipantStatus participantStatus,
        Instant jointedAt,
        Instant leftAt,
        Instant disconnectedAt
) {
}
