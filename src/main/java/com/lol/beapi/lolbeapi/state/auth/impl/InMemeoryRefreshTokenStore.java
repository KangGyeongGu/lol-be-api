package com.lol.beapi.lolbeapi.state.auth.impl;

import com.lol.beapi.lolbeapi.state.auth.dto.RefreshTokenState;
import com.lol.beapi.lolbeapi.state.auth.store.RefreshTokenStore;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class InMemeoryRefreshTokenStore implements RefreshTokenStore {

    private final ConcurrentHashMap<String, RefreshTokenState> store = new ConcurrentHashMap<>();

    @Override
    public void save(UUID userId, String tokenHash, Instant expiresAt) {
        store.put(tokenHash, new RefreshTokenState(userId, tokenHash, expiresAt));
    }

    @Override
    public Optional<RefreshTokenState> findByTokenHash(String tokenHash) {
        return Optional.ofNullable(store.get(tokenHash));
    }

    @Override
    public boolean delete(RefreshTokenState entry) {
        return store.remove(entry.tokenHash()) != null;
    }

    @Override
    public void deleteAllByUserId(UUID userId) {
        store.entrySet().removeIf(entry -> entry.getValue().userId().equals(userId));
    }
}
