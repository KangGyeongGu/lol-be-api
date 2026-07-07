package com.lol.beapi.lolbeapi.state.auth.dto;

import java.time.Instant;
import java.util.UUID;

public record RefreshTokenState(
        UUID userId,
        String tokenHash,
        Instant expiresAt
) {
    public boolean isExpired() {
        return expiresAt.isBefore(Instant.now());
    }
}
