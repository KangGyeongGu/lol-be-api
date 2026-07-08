package com.lol.beapi.lolbeapi.state.game.dto;

import java.time.Instant;
import java.util.UUID;

public record GameBanRecord(
        UUID id,
        UUID gameId,
        UUID userId,
        UUID algorithmId,
        Instant submittedAt
) {
}
