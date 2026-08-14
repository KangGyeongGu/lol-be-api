package com.lol.beapi.lolbeapi.common.event;

import com.lol.beapi.lolbeapi.common.dto.ErrorDetail;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import com.lol.beapi.lolbeapi.state.common.RedisKeyBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;

@Component
@Primary
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisEventPublisher implements EventPublisher {

    private static final String QUEUE_ERRORS = "/queue/errors";

    private final RedisTemplate<String, Object> redisTemplate;
    private final SimpMessagingTemplate messagingTemplate;

    @Override
    public <T> void broadcast(String topic, EventType type, T data) {
        publish(new StompBridgeMessage(StompBridgeMessage.TOPIC, topic, null, EventEnvelope.of(type, data)));
    }

    @Override
    public <T> void broadcast(String topic, EventType type, T data, Instant serverTime) {
        publish(new StompBridgeMessage(StompBridgeMessage.TOPIC, topic, null, EventEnvelope.of(type, data, serverTime)));
    }

    @Override
    public <T> void broadcastLocal(String topic, EventType type, T data) {
        messagingTemplate.convertAndSend(topic, EventEnvelope.of(type, data));
    }

    @Override
    public <T> void sendToUser(String userId, String destination, EventType type, T data) {
        publish(new StompBridgeMessage(StompBridgeMessage.USER, destination, userId, EventEnvelope.of(type, data)));
    }

    @Override
    public void sendError(String userId, ErrorCode errorCode, String message) {
        ErrorDetail errorData = ErrorDetail.of(errorCode.getCode(), message, Map.of());
        sendToUser(userId, QUEUE_ERRORS, EventType.ERROR, errorData);
    }

    private void publish(StompBridgeMessage message) {
        redisTemplate.convertAndSend(RedisKeyBuilder.STOMP_BRIDGE_CHANNEL, message);
    }
}
