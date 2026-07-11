package com.lol.beapi.lolbeapi.modules.room.util;

import com.lol.beapi.lolbeapi.common.exception.BusinessException;
import com.lol.beapi.lolbeapi.common.exception.ErrorCode;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

public final class CursorUtils {

    private CursorUtils() {
    }

    public static String encode(Instant updatedAt, UUID roomId) {
        String raw = updatedAt.toEpochMilli() + ":" + roomId;
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public record Decoded(Instant updatedAt, UUID roomId) {
    }

    public static Decoded decode(String cursor) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            String[] parts = raw.split(":", 2);

            return new Decoded(
                    Instant.ofEpochMilli(Long.parseLong(parts[0])),
                    UUID.fromString(parts[1])
            );
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.INVALID_CURSOR);
        }
    }
}
