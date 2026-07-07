package com.lol.beapi.lolbeapi.common.event;

import java.time.Instant;

public record EventEnvelope<T>(
        EventType type,
        T data,
        EventMeta meta
) {
    public static <T> EventEnvelope<T> of(EventType type, T data) {
        return new EventEnvelope<>(type, data, EventMeta.create());
    }

    public static <T> EventEnvelope<T> of(EventType type, T data, Instant serverTime) {
        return new EventEnvelope<>(type, data, EventMeta.create(serverTime));
    }
}
