package com.lol.beapi.lolbeapi.modules.room.event;

import com.lol.beapi.lolbeapi.common.security.SessionRegistry;
import com.lol.beapi.lolbeapi.modules.room.service.RoomPresenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketSessionEventHandler {

    private final RoomPresenceService roomPresenceService;
    private final SessionRegistry sessionRegistry;

    @EventListener
    public void onConnected(SessionConnectedEvent event) {
        Principal principal = StompHeaderAccessor.wrap(event.getMessage()).getUser();
        if (principal == null) return;

        try {
            roomPresenceService.markConnected(UUID.fromString(principal.getName()));
        } catch (Exception ex) {
            log.warn("WS reconnect 처리 실패: principal={}", principal.getName(), ex);
        }
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        String sessionId = StompHeaderAccessor.wrap(event.getMessage()).getSessionId();
        UUID userId = sessionRegistry.unregister(sessionId);
        if (userId == null) return;

        try {
            roomPresenceService.markDisconnected(userId);
        } catch (Exception ex) {
            log.warn("WS disconnect 처리 실패: userId={}", userId, ex);
        }
    }
}
