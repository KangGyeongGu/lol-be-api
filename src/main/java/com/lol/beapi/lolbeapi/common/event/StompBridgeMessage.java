package com.lol.beapi.lolbeapi.common.event;

public record StompBridgeMessage(
        String type,
        String destination,
        String userId,
        Object payload
) {
    public static final String TOPIC = "TOPIC";
    public static final String USER = "USER";
}
