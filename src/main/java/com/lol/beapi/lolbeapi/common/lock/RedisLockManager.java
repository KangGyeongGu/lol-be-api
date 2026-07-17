package com.lol.beapi.lolbeapi.common.lock;

import com.lol.beapi.lolbeapi.common.exception.BusinessException;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

@Component
@Primary
@ConditionalOnExpression("${app.redis.enabled} and ${app.lock.distributed}")
@RequiredArgsConstructor
public class RedisLockManager implements LockManager {

    private static final String PREFIX = "lol:lock:";
    private static final Duration ACQUIRE_TIMEOUT = Duration.ofSeconds(3);
    private static final long SPIN_MILLIS = 50;

    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('GET', KEYS[1]) == ARGV[1] then return redis.call('DEL', KEYS[1]) else return 0 end", Long.class);

    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public <T> T runWithLock(String key, Duration ttl, Supplier<T> action) {
        String fullKey = PREFIX + key;
        String token = UUID.randomUUID().toString();

        long deadline = System.nanoTime() + ACQUIRE_TIMEOUT.toNanos();
        boolean acquired = false;
        while (System.nanoTime() < deadline) {
            if (!acquire(fullKey, token, ttl)) {
                acquired = true;
                break;
            }

            try {
                Thread.sleep(SPIN_MILLIS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                break;
            }
        }

        if (!acquired) {
            throw new BusinessException(ErrorCode.CONCURRENT_REQUEST);
        }

        try {
            return action.get();
        } finally {
            release(fullKey, token);
        }
    }

    @Override
    public boolean tryRunWithLock(String key, Duration ttl, Runnable action) {
        String fullKey = PREFIX + key;
        String token = UUID.randomUUID().toString();
        if (!acquire(fullKey, token, ttl)) return false;

        try {
            action.run();
            return true;
        } finally {
            release(fullKey, token);
        }
    }

    private boolean acquire(String fullKey, String token, Duration ttl) {
        Boolean ok = stringRedisTemplate.opsForValue().setIfAbsent(fullKey, token, ttl);
        return Boolean.TRUE.equals(ok);
    }

    private void release(String fullKey, String token) {
        stringRedisTemplate.execute(UNLOCK_SCRIPT, List.of(fullKey), token);
    }
}
