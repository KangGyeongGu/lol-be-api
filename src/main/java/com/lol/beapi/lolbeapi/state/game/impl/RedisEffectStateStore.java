package com.lol.beapi.lolbeapi.state.game.impl;

import com.lol.beapi.lolbeapi.state.common.RedisKeyBuilder;
import com.lol.beapi.lolbeapi.state.game.dto.ActiveEffectState;
import com.lol.beapi.lolbeapi.state.game.dto.EffectKind;
import com.lol.beapi.lolbeapi.state.game.store.EffectStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@Primary
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisEffectStateStore implements EffectStateStore {

    private static final Duration HASH_SAFETY_TTL = Duration.ofHours(24);

    private final RedisTemplate<String, Object> redisTemplate;

    @Override
    public void saveEffect(ActiveEffectState effect, Duration ttl) {
        String key = RedisKeyBuilder.effects(effect.gameId());
        redisTemplate.opsForHash().put(key, effect.uniqueId().toString(), effect);

        Long existingTtl = redisTemplate.getExpire(key);
        if (existingTtl < 0) {
            redisTemplate.expire(key, HASH_SAFETY_TTL);
        }
    }

    @Override
    public List<ActiveEffectState> getActiveEffects(UUID gameId) {
        Instant now = Instant.now();
        List<ActiveEffectState> result = new ArrayList<>();
        for (ActiveEffectState effect : getAllEffects(gameId)) {
            if (effect.isActiveAt(now)) {
                result.add(effect);
            }
        }
        return result;
    }

    @Override
    public List<ActiveEffectState> getActiveEffectsForUser(UUID gameId, UUID userId) {
        Instant now = Instant.now();
        List<ActiveEffectState> result = new ArrayList<>();
        for (ActiveEffectState effect : getAllEffects(gameId)) {
            if (effect.isActiveAt(now) && effect.userId().equals(userId)) {
                result.add(effect);
            }
        }
        return result;
    }

    @Override
    public Optional<ActiveEffectState> getActiveShield(UUID gameId, UUID userId) {
        Instant now = Instant.now();
        for (ActiveEffectState effect : getAllEffects(gameId)) {
            if (effect.isActiveAt(now) && effect.userId().equals(userId) && effect.kind() == EffectKind.SHIELD) {
                return Optional.of(effect);
            }
        }
        return Optional.empty();
    }

    @Override
    public List<ActiveEffectState> getActiveItemEffectsForUser(UUID gameId, UUID userId) {
        Instant now = Instant.now();
        List<ActiveEffectState> result = new ArrayList<>();
        for (ActiveEffectState effect : getAllEffects(gameId)) {
            if (effect.isActiveAt(now) && effect.userId().equals(userId) && effect.kind() == EffectKind.ITEM) {
                result.add(effect);
            }
        }
        return result;
    }

    @Override
    public List<ActiveEffectState> getAllEffects(UUID gameId) {
        List<Object> values = redisTemplate.opsForHash().values(RedisKeyBuilder.effects(gameId));
        if (values.isEmpty()) return List.of();

        List<ActiveEffectState> effects = new ArrayList<>(values.size());
        for (Object value : values) {
            effects.add((ActiveEffectState) value);
        }
        return effects;
    }

    @Override
    public void removeEffect(UUID gameId, UUID uniqueId) {
        redisTemplate.opsForHash().delete(RedisKeyBuilder.effects(gameId), uniqueId.toString());
    }

    @Override
    public void clear(UUID gameId) {
        redisTemplate.delete(RedisKeyBuilder.effects(gameId));
    }
}
