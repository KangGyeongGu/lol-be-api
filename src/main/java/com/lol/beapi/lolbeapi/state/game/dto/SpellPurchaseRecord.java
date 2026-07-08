package com.lol.beapi.lolbeapi.state.game.dto;

import java.time.Instant;
import java.util.UUID;

public record SpellPurchaseRecord(
        UUID id,
        UUID gameId,
        UUID userId,
        UUID spellId,
        int quantity,
        int unitPrice,
        int totalPrice,
        Instant purchasedAt
) {
}
