package com.lol.beapi.lolbeapi.modules.room.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "room.cleanup")
public record RoomCleanupProperties(
        long intervalMs,
        long disconnectTimeoutSec
) {
}
