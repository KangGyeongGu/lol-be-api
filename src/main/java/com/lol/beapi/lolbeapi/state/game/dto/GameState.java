package com.lol.beapi.lolbeapi.state.game.dto;

import java.time.Instant;
import java.util.UUID;

public record GameState(
        UUID id,
        UUID roomId,
        String gameType,
        String stage,
        Instant stageStartedAt,
        Instant stageDeadlineAt,
        Instant startedAt,
        Instant finishedAt,
        UUID finalBannedAlgorithmId,
        UUID finalPickedAlgorithmId,
        Instant createdAt
) {
    public long calculateRemainingMs() {
        if (stageDeadlineAt == null) {
            return 0L;
        }

        long remaining = stageDeadlineAt.toEpochMilli() - Instant.now().toEpochMilli();
        return Math.max(0L, remaining);
    }
}
