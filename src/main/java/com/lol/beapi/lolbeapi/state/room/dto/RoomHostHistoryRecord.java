package com.lol.beapi.lolbeapi.state.room.dto;

import com.lol.beapi.lolbeapi.modules.room.domain.HostChangeReason;

import java.time.Instant;
import java.util.UUID;

public record RoomHostHistoryRecord(
        UUID roomId,
        UUID fromUserId,
        UUID toUserId,
        HostChangeReason reason,
        Instant changedAt
) {
}
