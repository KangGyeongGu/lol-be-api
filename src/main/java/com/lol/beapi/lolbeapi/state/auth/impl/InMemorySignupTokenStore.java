package com.lol.beapi.lolbeapi.state.auth.impl;

import com.lol.beapi.lolbeapi.common.exception.BusinessException;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import com.lol.beapi.lolbeapi.state.auth.store.SignupTokenStore;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class InMemorySignupTokenStore implements SignupTokenStore {

    private final ConcurrentHashMap<String, Instant> usedJtis = new ConcurrentHashMap<>();

    @Override
    public void markAsUsed(String jti, Instant expiry) {
        if (usedJtis.putIfAbsent(jti, expiry) != null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "이미 사용된 가입 토큰입니다.");
        }

        usedJtis.entrySet().removeIf(entry -> entry.getValue().isBefore(Instant.now()));
    }
}
