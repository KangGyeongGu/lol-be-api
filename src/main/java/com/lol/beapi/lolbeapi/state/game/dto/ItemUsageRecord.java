package com.lol.beapi.lolbeapi.state.game.dto;

import java.time.Instant;
import java.util.UUID;

public record ItemUsageRecord(
        UUID id,
        UUID gameId,
        UUID fromUserId,
        UUID toUserId,
        UUID itemId,
        Instant usedAt
) {
}
