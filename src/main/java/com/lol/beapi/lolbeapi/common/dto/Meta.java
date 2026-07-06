package com.lol.beapi.lolbeapi.common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

public record Meta(
        @JsonProperty("requestId")
        String requestId,

        @JsonProperty("serverTime")
        Instant serverTime
) {
    public static Meta create(String requestId) {
        return new Meta(requestId, Instant.now());
    }
}
