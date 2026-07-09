package com.lol.beapi.lolbeapi.modules.room.event;

import com.lol.beapi.lolbeapi.modules.room.domain.ParticipantStatus;
import com.lol.beapi.lolbeapi.modules.room.web.response.RoomSummaryResponse;

import java.time.Instant;
import java.util.UUID;

public interface RoomEventPublisher {

    void roomListUpsert(RoomSummaryResponse room, long listVersion);

    void roomListRemoved(UUID roomId, long listVersion, String reason);

    void roomPlayerJoined(UUID roomId, RoomPlayerSummary player);

    void roomPlayerLeft(UUID roomId, UUID userId);

    void roomPlayerReady(UUID roomId, UUID userId, ParticipantStatus status);

    void roomHostChanged(UUID roomId, UUID kickedUserId, UUID kickedByUserId, String reason);

    void roomKicked(UUID roomId, UUID kickedUserId, UUID kickedByUserId, Instant kickedAt);

    void roomGameStarted(UUID roomId, UUID gameId, String gameType, String pageRoute,
                         Instant stageStartedAt, Instant stageDeadlineAt, long remainingMs);
}
