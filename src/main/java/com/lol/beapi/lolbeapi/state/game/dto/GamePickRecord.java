package com.lol.beapi.lolbeapi.state.game.dto;

import java.time.Instant;
import java.util.UUID;

public record GamePickRecord(
        UUID id,
        UUID gameId,
        UUID userId,
        UUID algorithmId,
        Instant submittedAt
) {
}
