package com.lol.beapi.lolbeapi.common.event;

import com.lol.beapi.lolbeapi.common.exception.ErrorCode;

import java.time.Instant;

public interface EventPublisher {

    <T> void broadcast(String topic, EventType type, T data);

    <T> void broadcast(String topic, EventType type, T data, Instant serverTime);

    <T> void broadcastLocal(String topic, EventType type, T data);

    <T> void sendToUser(String userId, String destination, EventType type, T data);

    void sendError(String userId, ErrorCode errorCode, String message);
}
