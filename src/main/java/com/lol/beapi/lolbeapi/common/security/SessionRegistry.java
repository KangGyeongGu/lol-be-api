package com.lol.beapi.lolbeapi.common.security;

import com.lol.beapi.lolbeapi.common.exception.BusinessException;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class SessionRegistry {

    private final ConcurrentHashMap<UUID, String> userToSession = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, UUID> sessionToUser = new ConcurrentHashMap<>();

    public void register(String sessionId, UUID userId) {
        userToSession.compute(userId, (existingUserId, existing) -> {
            if (existing != null && !existing.equals(sessionId)) {
                throw new BusinessException(ErrorCode.ALREADY_CONNECTED);
            }
            return sessionId;
        });

        sessionToUser.put(sessionId, userId);
    }

    public UUID unregister(String sessionId) {
        UUID userId = sessionToUser.remove(sessionId);
        if (userId != null) {
            userToSession.remove(userId, sessionId);
        }
        return userId;
    }

    public Optional<UUID> getUserId(String sessionId) {
        return Optional.ofNullable(sessionToUser.get(sessionId));
    }
}
