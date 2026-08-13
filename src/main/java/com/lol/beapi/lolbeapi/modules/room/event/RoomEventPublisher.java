package com.lol.beapi.lolbeapi.modules.room.event;

import com.lol.beapi.lolbeapi.modules.room.domain.ParticipantStatus;

import java.time.Instant;
import java.util.UUID;

public interface RoomEventPublisher {

    void roomListUpsert(UUID roomId, long listVersion);

    void roomListRemoved(UUID roomId, long listVersion);

    void roomPlayerJoined(UUID roomId, RoomPlayerSummary player);

    void roomPlayerLeft(UUID roomId, UUID userId);

    void roomPlayerReady(UUID roomId, UUID userId, ParticipantStatus status);

    void roomHostChanged(UUID roomId, UUID fromUserId, UUID newHostUserId, String reason);

    void roomKicked(UUID roomId, UUID kickedUserId, UUID kickedByUserId, Instant kickedAt);

    void roomGameStarted(UUID roomId, UUID gameId, String gameType, String pageRoute,
                         Instant stageStartedAt, Instant stageDeadlineAt, long remainingMs);
}
