package com.lol.beapi.lolbeapi.state.game.dto;

import java.time.Instant;
import java.util.UUID;

public record ActiveEffectState(
        UUID gameId,
        UUID userId,
        UUID fromUserId,
        UUID sourceId,
        UUID uniqueId,
        EffectKind kind,
        Instant startedAt,
        Instant expiresAt
) {
    public static ActiveEffectState item(UUID gameId, UUID targetUserId, UUID fromUserId, UUID itemId, UUID uniqueId, Instant startedAt, Instant expiresAt) {
        return new ActiveEffectState(gameId, targetUserId, fromUserId, itemId, uniqueId, EffectKind.ITEM, startedAt, expiresAt);
    }

    public static ActiveEffectState shield(UUID gameId, UUID userId, UUID spellId, UUID uniqueId, Instant startedAt, Instant expiresAt) {
        return new ActiveEffectState(gameId, userId, userId, spellId, uniqueId, EffectKind.SHIELD, startedAt, expiresAt);
    }

    public static ActiveEffectState timedSpell(UUID gameId, UUID userId, UUID spellId, UUID uniqueId, Instant startedAt, Instant expiresAt) {
        return new ActiveEffectState(gameId, userId, userId, spellId, uniqueId, EffectKind.TIMED_SPELL, startedAt, expiresAt);
    }

    public ActiveEffectState withExpiry(Instant newStartedAt, Instant newExpiresAt) {
        return new ActiveEffectState(gameId, userId, fromUserId, sourceId, uniqueId, kind, newStartedAt, newExpiresAt);
    }

    public boolean isActiveAt(Instant now) {
        return expiresAt.isAfter(now);
    }
}
