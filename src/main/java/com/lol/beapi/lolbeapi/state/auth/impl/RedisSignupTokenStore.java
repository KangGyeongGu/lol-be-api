package com.lol.beapi.lolbeapi.state.auth.impl;

import com.lol.beapi.lolbeapi.common.exception.BusinessException;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import com.lol.beapi.lolbeapi.state.auth.store.SignupTokenStore;
import com.lol.beapi.lolbeapi.state.common.RedisKeyBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Component
@Primary
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisSignupTokenStore implements SignupTokenStore {

    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public void markAsUsed(String jti, Instant expiry) {
        Duration ttl = Duration.between(Instant.now(), expiry);
        if (ttl.isNegative() || ttl.isZero()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "만료된 가입 토큰입니다.");
        }

        Boolean first = stringRedisTemplate.opsForValue()
                .setIfAbsent(RedisKeyBuilder.signupUsed(jti), "1", ttl);
        if (Boolean.FALSE.equals(first)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "이미 사용된 가입 토큰입니다.");
        }

    }
}
