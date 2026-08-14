package com.lol.beapi.lolbeapi.modules.room.scheduler;

import com.lol.beapi.lolbeapi.common.event.EventPublisher;
import com.lol.beapi.lolbeapi.common.event.EventType;
import com.lol.beapi.lolbeapi.modules.room.web.response.RoomSummaryResponse;
import com.lol.beapi.lolbeapi.state.room.dto.RoomState;
import com.lol.beapi.lolbeapi.state.room.index.RoomListChangeIndex;
import com.lol.beapi.lolbeapi.state.room.store.RoomStateStore;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.lol.beapi.lolbeapi.modules.room.event.RoomEventData.*;
import static com.lol.beapi.lolbeapi.state.room.index.RoomListChangeIndex.*;

@Component
@RequiredArgsConstructor
public class RoomListBroadcastScheduler {

    private static final String TOPIC_ROOM_LIST = "/topic/rooms/list";
    private static final long FLUSH_INTERVAL_MS = 200;
    private static final long DIRTY_RETENTION_VERSIONS = 10_000;

    private final EventPublisher eventPublisher;
    private final RoomStateStore roomStateStore;
    private final RoomListChangeIndex roomListChangeIndex;

    private volatile long lastVersion = -1;

    @Scheduled(fixedDelay = FLUSH_INTERVAL_MS)
    public void flush() {
        if (lastVersion < 0) {
            lastVersion = roomStateStore.getListVersion();
            return;
        }

        List<DirtyRoom> changed = roomListChangeIndex.getDirtySince(lastVersion);
        if (changed.isEmpty()) return;

        long maxVersion = lastVersion;
        List<UUID> changedIds = new ArrayList<>(changed.size());
        for (DirtyRoom dirtyRoom : changed) {
            changedIds.add(dirtyRoom.roomId());

            if (dirtyRoom.version() > maxVersion) {
                maxVersion = dirtyRoom.version();
            }
        }

        Map<UUID, RoomState> rooms = roomStateStore.getRooms(changedIds);
        Map<UUID, Long> counts = roomStateStore.getActivePlayerCounts(changedIds);

        List<RoomSummaryResponse> upserts = new ArrayList<>();
        List<RemovedRoom> removed = new ArrayList<>();
        for (UUID roomId : changedIds) {
            RoomState state = rooms.get(roomId);

            if (state != null) {
                upserts.add(RoomSummaryResponse.from(state, counts.getOrDefault(roomId, 0L)));
            } else {
                removed.add(new RemovedRoom(roomId.toString(), "REMOVED"));
            }
        }

        lastVersion = maxVersion;

        eventPublisher.broadcastLocal(TOPIC_ROOM_LIST, EventType.ROOM_LIST_CHANGED, new RoomListChangedEventData(upserts, removed, maxVersion));

        roomListChangeIndex.trimBelow(maxVersion - DIRTY_RETENTION_VERSIONS);
    }
}
