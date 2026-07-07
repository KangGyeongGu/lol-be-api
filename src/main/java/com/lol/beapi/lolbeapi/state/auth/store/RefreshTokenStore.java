package com.lol.beapi.lolbeapi.state.auth.store;

import com.lol.beapi.lolbeapi.state.auth.dto.RefreshTokenState;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenStore {

    void save(UUID userId, String tokenHash, Instant expiresAt);

    Optional<RefreshTokenState> findByTokenHash(String tokenHash);

    boolean delete(RefreshTokenState entry);

    void deleteAllByUserId(UUID userId);
}
