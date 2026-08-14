package com.lol.beapi.lolbeapi.common.event;

import com.lol.beapi.lolbeapi.common.dto.ErrorDetail;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.View;

import java.time.Instant;

@Component
@RequiredArgsConstructor
public class StompEventPublisher implements EventPublisher {

    private static final String QUEUE_ERRORS = "/queue/errors";

    private final SimpMessagingTemplate messagingTemplate;
    private final View error;

    @Override
    public <T> void broadcast(String topic, EventType type, T data) {
        messagingTemplate.convertAndSend(topic, EventEnvelope.of(type, data));
    }

    @Override
    public <T> void broadcast(String topic, EventType type, T data, Instant serverTime) {
        messagingTemplate.convertAndSend(topic, EventEnvelope.of(type, data, serverTime));
    }

    @Override
    public <T> void broadcastLocal(String topic, EventType type, T data) {
        messagingTemplate.convertAndSend(topic, EventEnvelope.of(type, data));
    }

    @Override
    public <T> void sendToUser(String userId, String destination, EventType type, T data) {
        messagingTemplate.convertAndSendToUser(userId, destination, EventEnvelope.of(type, data));
    }

    @Override
    public void sendError(String userId, ErrorCode errorCode, String message) {
        ErrorDetail errorData = ErrorDetail.of(errorCode.getCode(), message);
        sendToUser(userId, QUEUE_ERRORS, EventType.ERROR, errorData);
    }
}
