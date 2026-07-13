package com.lol.beapi.lolbeapi.state.game.impl;

import com.lol.beapi.lolbeapi.state.game.dto.ActiveEffectState;
import com.lol.beapi.lolbeapi.state.game.dto.EffectKind;
import com.lol.beapi.lolbeapi.state.game.store.EffectStateStore;
import org.springframework.stereotype.Component;
import org.springframework.web.server.CoWebFilterChain;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

@Component
public class InMemoryEffectStateStore implements EffectStateStore {

    private final ConcurrentHashMap<UUID, ConcurrentHashMap<UUID, ActiveEffectState>> effectsByGame = new ConcurrentHashMap<>();

    @Override
    public void saveEffect(ActiveEffectState effect, Duration ttl) {
        ConcurrentHashMap<UUID, ActiveEffectState> bucket = effectsByGame.computeIfAbsent(effect.gameId(), id -> new ConcurrentHashMap<>());
        bucket.put(effect.uniqueId(), effect);
    }

    @Override
    public List<ActiveEffectState> getActiveEffects(UUID gameId) {
        Instant now = Instant.now();
        return bucketStream(gameId)
                .filter(effect -> effect.isActiveAt(now))
                .toList();
    }

    @Override
    public List<ActiveEffectState> getActiveEffectsForUser(UUID gameId, UUID userId) {
        Instant now = Instant.now();
        return bucketStream(gameId)
                .filter(effect -> effect.isActiveAt(now))
                .filter(effect -> effect.userId().equals(userId))
                .toList();
    }

    @Override
    public Optional<ActiveEffectState> getActiveShield(UUID gameId, UUID userId) {
        Instant now = Instant.now();
        return bucketStream(gameId)
                .filter(effect -> effect.isActiveAt(now))
                .filter(effect -> effect.userId().equals(userId))
                .filter(effect -> effect.kind() == EffectKind.SHIELD)
                .findFirst();
    }

    @Override
    public List<ActiveEffectState> getActiveItemEffectsForUser(UUID gameId, UUID userId) {
        Instant now = Instant.now();
        return bucketStream(gameId)
                .filter(effect -> effect.isActiveAt(now))
                .filter(effect -> effect.userId().equals(userId))
                .filter(effect -> effect.kind() == EffectKind.ITEM)
                .toList();
    }

    @Override
    public List<ActiveEffectState> getAllEffects(UUID gameId) {
        return bucketStream(gameId).toList();
    }

    @Override
    public void removeEffect(UUID gameId, UUID uniqueId) {
        ConcurrentHashMap<UUID, ActiveEffectState> bucket = effectsByGame.get(gameId);
        if (bucket != null) {
            bucket.remove(uniqueId);
        }
    }

    @Override
    public void clear(UUID gameId) {
        effectsByGame.remove(gameId);
    }

    private Stream<ActiveEffectState> bucketStream(UUID gameId) {
        ConcurrentHashMap<UUID, ActiveEffectState> bucket = effectsByGame.get(gameId);
        if (bucket == null) {
            return Stream.empty();
        }
        return bucket.values().stream();
    }
}
