package com.lol.beapi.lolbeapi.state.auth.impl;

import com.lol.beapi.lolbeapi.state.auth.dto.RefreshTokenState;
import com.lol.beapi.lolbeapi.state.auth.store.RefreshTokenStore;
import com.lol.beapi.lolbeapi.state.common.RedisKeyBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@Primary
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisRefreshTokenStore implements RefreshTokenStore {

    private final RedisTemplate<String, Object> redisTemplate;
    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public void save(UUID userId, String tokenHash, Instant expiresAt) {
        Duration ttl = Duration.between(Instant.now(), expiresAt);
        if (ttl.isNegative() || ttl.isZero()) return;

        redisTemplate.opsForValue().set(
                RedisKeyBuilder.refreshToken(tokenHash),
                new RefreshTokenState(userId, tokenHash, expiresAt),
                ttl);

        String userKey = RedisKeyBuilder.refreshUser(userId);
        stringRedisTemplate.opsForSet().add(userKey, tokenHash);
        stringRedisTemplate.expire(userKey, ttl);
    }

    @Override
    public Optional<RefreshTokenState> findByTokenHash(String tokenHash) {
        Object value = redisTemplate.opsForValue().get(RedisKeyBuilder.refreshToken(tokenHash));
        return Optional.ofNullable((RefreshTokenState) value);
    }

    @Override
    public boolean delete(RefreshTokenState entry) {
        Boolean deleted = redisTemplate.delete(RedisKeyBuilder.refreshToken(entry.tokenHash()));
        stringRedisTemplate.opsForSet().remove(RedisKeyBuilder.refreshUser(entry.userId()), entry.tokenHash());
        return Boolean.TRUE.equals(deleted);
    }

    @Override
    public void deleteAllByUserId(UUID userId) {
        String userKey = RedisKeyBuilder.refreshUser(userId);
        Set<String> hashes = stringRedisTemplate.opsForSet().members(userKey);
        if (hashes != null && !hashes.isEmpty()) {
            List<String> tokenKeys = hashes.stream()
                    .map(RedisKeyBuilder::refreshToken)
                    .collect(Collectors.toList());
            redisTemplate.delete(tokenKeys);
        }
        stringRedisTemplate.delete(userKey);
    }
}
