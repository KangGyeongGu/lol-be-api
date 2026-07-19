package com.lol.beapi.lolbeapi.modules.game.service;

import com.lol.beapi.lolbeapi.state.game.dto.GameSnapshot;
import com.lol.beapi.lolbeapi.state.game.store.GameStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
public class GameStateCache {

    private static final long TTL_MS = 1000;

    private final GameStateStore gameStateStore;
    private final ConcurrentHashMap<UUID, Entry> cache = new ConcurrentHashMap<>();

    private record Entry(GameSnapshot snapshot, long expiresAt) {
    }

    public Optional<GameSnapshot> get(UUID gameId) {
        long now = System.currentTimeMillis();
        Entry entry = cache.get(gameId);
        if (entry != null && now < entry.expiresAt()) {
            return Optional.of(entry.snapshot());
        }

        return gameStateStore.getGame(gameId)
                .map(game -> {
                    GameSnapshot snapshot = new GameSnapshot(game, gameStateStore.getGamePlayers(gameId));
                    cache.put(gameId, new Entry(snapshot, now + TTL_MS));
                    return snapshot;
                })
                .or(() -> {
                    cache.remove(gameId);
                    return Optional.empty();
                });
    }

    public void put(GameSnapshot snapshot) {
        cache.put(snapshot.game().id(), new Entry(snapshot, System.currentTimeMillis() + TTL_MS));
    }

    public void evict(UUID gameId) {
        cache.remove(gameId);
    }
}
