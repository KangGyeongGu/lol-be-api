package com.lol.beapi.lolbeapi.state.game.dto;

import java.time.Instant;
import java.util.UUID;

public record SpellUsageRecord(
        UUID id,
        UUID gameId,
        UUID userId,
        UUID spellId,
        Instant usedAt
) {
}
