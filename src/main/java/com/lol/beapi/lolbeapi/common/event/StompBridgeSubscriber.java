package com.lol.beapi.lolbeapi.common.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.lang.Nullable;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class StompBridgeSubscriber implements MessageListener {

    private final SimpMessagingTemplate messagingTemplate;
    private final GenericJackson2JsonRedisSerializer serializer;

    @Override
    public void onMessage(Message message, @Nullable byte[] pattern) {
        Object deserialized = serializer.deserialize(message.getBody());
        if (!(deserialized instanceof StompBridgeMessage bridge)) {
            log.warn("StompBridgeSubscriber: 역직렬화 실패 또는 알 수 없는 타입");
            return;
        }

        if (StompBridgeMessage.USER.equals(bridge.type())) {
            messagingTemplate.convertAndSendToUser(bridge.userId(), bridge.destination(), bridge.payload());
        } else {
            messagingTemplate.convertAndSend(bridge.destination(), bridge.payload());
        }
    }
}
