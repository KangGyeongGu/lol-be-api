package com.lol.beapi.lolbeapi.modules.room.event;

import com.lol.beapi.lolbeapi.common.event.EventPublisher;
import com.lol.beapi.lolbeapi.common.event.EventType;
import com.lol.beapi.lolbeapi.modules.room.domain.ParticipantStatus;
import com.lol.beapi.lolbeapi.modules.room.web.response.RoomSummaryResponse;
import com.lol.beapi.lolbeapi.state.room.store.RoomStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

import static com.lol.beapi.lolbeapi.modules.room.event.RoomEventData.*;

@Component
@RequiredArgsConstructor
public class StompRoomEventPublisher implements RoomEventPublisher {

    private static final String TOPIC_ROOM_LIST = "/topic/rooms/list";
    private static final String TOPIC_ROOM_ROBBY = "/topic/rooms/%s/lobby";
    private static final String QUEUE_ROOMS = "/queue/rooms";

    private final EventPublisher eventPublisher;
    private final RoomStateStore roomStateStore;

    @Override
    public void roomListUpsert(RoomSummaryResponse room, long listVersion) {
        var data = new RoomListUpsertEventData(room, listVersion);
        eventPublisher.broadcast(TOPIC_ROOM_LIST, EventType.ROOM_LIST_UPSERT, data);
    }

    @Override
    public void roomListRemoved(UUID roomId, long listVersion, String reason) {
        var data = new RoomListRemovedEventData(roomId.toString(), listVersion, reason);
        eventPublisher.broadcast(TOPIC_ROOM_LIST, EventType.ROOM_LIST_REMOVED, data);
    }

    @Override
    public void roomPlayerJoined(UUID roomId, RoomPlayerSummary player) {
        var data = new RoomPlayerJoinedEventData(roomId.toString(), player);
        eventPublisher.broadcast(lobbyTopic(roomId), EventType.ROOM_PLAYER_JOINED, data);
    }

    @Override
    public void roomPlayerLeft(UUID roomId, UUID userId) {
        var data = new RoomPlayerLeftEventData(roomId.toString(), resolvePlayerId(roomId, userId));
        eventPublisher.broadcast(lobbyTopic(roomId), EventType.ROOM_PLAYER_LEFT, data);
    }

    @Override
    public void roomPlayerReady(UUID roomId, UUID userId, ParticipantStatus status) {
        var data = new RoomPlayerReadyEventData(roomId.toString(), resolvePlayerId(roomId, userId), status.name());
        eventPublisher.broadcast(lobbyTopic(roomId), EventType.ROOM_PLAYER_READY, data);
    }

    @Override
    public void roomHostChanged(UUID roomId, UUID fromUserId, UUID newHostUserId, String reason) {
        var data = new RoomHostChangedEventData(
                roomId.toString(),
                fromUserId != null ? resolvePlayerId(roomId, fromUserId) : null,
                resolvePlayerId(roomId, newHostUserId),
                reason
        );
        eventPublisher.broadcast(lobbyTopic(roomId), EventType.ROOM_HOST_CHANGED, data);
    }

    @Override
    public void roomKicked(UUID roomId, UUID kickedUserId, UUID kickedByUserId, Instant kickedAt) {
        var data = new RoomKickedEventData(
                roomId.toString(),
                resolvePlayerId(roomId, kickedByUserId),
                kickedAt
        );
        eventPublisher.sendToUser(
                kickedUserId.toString(),
                QUEUE_ROOMS,
                EventType.ROOM_KICKED,
                data
        );
    }

    @Override
    public void roomGameStarted(UUID roomId, UUID gameId, String gameType, String pageRoute, Instant stageStartedAt, Instant stageDeadlineAt, long remainingMs) {
        var data = new RoomGameStartedEventData(
                roomId.toString(),
                gameId.toString(),
                gameType,
                pageRoute,
                stageStartedAt,
                stageDeadlineAt,
                remainingMs
        );
        eventPublisher.broadcast(lobbyTopic(roomId), EventType.ROOM_GAME_STARTED, data);
    }

    private String lobbyTopic(UUID roomId) {
        return String.format(TOPIC_ROOM_ROBBY, roomId);
    }

    private String resolvePlayerId(UUID roomId, UUID userId) {
        return roomStateStore.getPlayers(roomId)
                .stream()
                .filter(p -> p.userId().equals(userId))
                .map(p -> p.id().toString())
                .findFirst()
                .orElse(userId.toString());
    }
}
