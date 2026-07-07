package com.lol.beapi.lolbeapi.common.event;

import java.time.Instant;
import java.util.UUID;

public record EventMeta(
        String eventId,
        Instant serverTime
) {
    public static EventMeta create() {
        return new EventMeta(UUID.randomUUID().toString(), Instant.now());
    }

    public static EventMeta create(Instant serverTime) {
        return new EventMeta(UUID.randomUUID().toString(), serverTime);
    }
}
