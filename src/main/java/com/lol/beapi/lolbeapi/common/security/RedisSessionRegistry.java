package com.lol.beapi.lolbeapi.common.security;

import com.lol.beapi.lolbeapi.common.exception.BusinessException;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import com.lol.beapi.lolbeapi.state.common.RedisKeyBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@Primary
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisSessionRegistry extends SessionRegistry {

    private static final DefaultRedisScript<Long> REGISTER_SCRIPT = new DefaultRedisScript<>("""
            local existing = redis.call('GET', KEYS[1])
            if existing and existing ~= ARGV[1] then
                return 0
            end
            redis.call('SET', KEYS[1], ARGV[1])
            redis.call('SET', KEYS[2], ARGV[2])
            return 1
            """, Long.class);

    private static final DefaultRedisScript<Long> DEL_IF_VALUE_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('GET', KEYS[1]) == ARGV[1] then return redis.call('DEL', KEYS[1]) else return 0 end", Long.class);

    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public void register(String sessionId, UUID userId) {
        Long result = stringRedisTemplate.execute(
                REGISTER_SCRIPT,
                List.of(
                        RedisKeyBuilder.wsUserSession(userId),
                        RedisKeyBuilder.wsSessionUser(sessionId),
                        sessionId,
                        userId.toString()));

        if (result != 1L) {
            throw new BusinessException(ErrorCode.ALREADY_CONNECTED);
        }
    }

    @Override
    public UUID unregister(String sessionId) {
        String sessionKey = RedisKeyBuilder.wsSessionUser(sessionId);
        String userId = stringRedisTemplate.opsForValue().get(sessionKey);
        stringRedisTemplate.delete(sessionKey);
        if (userId == null) return null;

        stringRedisTemplate.execute(
                DEL_IF_VALUE_SCRIPT,
                List.of(
                        RedisKeyBuilder.wsUserSession(UUID.fromString(userId)),
                        sessionId));

        return UUID.fromString(userId);
    }

    @Override
    public Optional<UUID> getUserId(String sessionId) {
        String userId = stringRedisTemplate.opsForValue().get(RedisKeyBuilder.wsSessionUser(sessionId));
        return userId == null ? Optional.empty() : Optional.of(UUID.fromString(userId));
    }
}
